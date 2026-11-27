package com.personal.smartpark;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A plate stays with its customer forever, and a customer's phone number never changes. */
class PermanentIdentityTest extends AbstractIntegrationTest {

    @Test
    void profileUpdateCannotChangeThePhone() throws Exception {
        Actor c = registerCustomer("c@smartpark.test");
        mvc.perform(authPut("/api/customers/me", c.token(), "{\"name\":\"New Name\",\"phone\":\"+910000000000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.phone").value("+919876543210"));
    }

    @Test
    void databaseRejectsPhoneAndPlateChangesEvenOutsideTheApi() throws Exception {
        Actor c = registerCustomer("c@smartpark.test");
        long car = registerVehicle(c, "PB11AA1000", "CAR");
        assertThatThrownBy(() -> jdbc.update("UPDATE users SET phone = '+910000000000' WHERE id = ?", c.userId()))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_users_phone_immutable");
        assertThatThrownBy(() -> jdbc.update("UPDATE vehicles SET plate_number = 'PB11ZZ9999' WHERE id = ?", car))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_vehicles_identity_immutable");
        assertThatThrownBy(() -> jdbc.update("UPDATE vehicles SET owner_user_id = NULL WHERE id = ?", car))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void usedVehicleStaysOnTheAccountAndCannotMoveToAnotherCustomer() throws Exception {
        Actor admin = createAdmin();
        Actor operator = createOperator(admin, "op@smartpark.test", "EMP-1");
        Actor alice = registerCustomer("alice@smartpark.test");
        Actor bob = registerCustomer("bob@smartpark.test");
        long car = registerVehicle(alice, "PB11AA2000", "CAR");
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(car))).andExpect(status().isCreated());
        mvc.perform(authPost("/api/parking/exit", operator.token(), exitJson("PB11AA2000", "CASH"))).andExpect(status().isOk());

        mvc.perform(authDelete("/api/customers/me/vehicles/" + car, alice.token()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VEHICLE_HAS_HISTORY"));
        mvc.perform(authPost("/api/customers/me/vehicles", bob.token(),
                "{\"plateNumber\":\"PB 11 AA 2000\",\"model\":\"X\",\"vehicleType\":\"CAR\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLATE_ALREADY_REGISTERED"));
        assertThat(count("SELECT owner_user_id FROM vehicles WHERE id = ?", car)).isEqualTo(alice.userId());
    }

    @Test
    void unusedVehicleCanStillBeRemovedToFixATypo() throws Exception {
        Actor c = registerCustomer("c@smartpark.test");
        long car = registerVehicle(c, "PB11AA3000", "CAR");
        mvc.perform(authDelete("/api/customers/me/vehicles/" + car, c.token())).andExpect(status().isNoContent());
    }
}

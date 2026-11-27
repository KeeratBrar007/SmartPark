package com.personal.smartpark;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccessControlTest extends AbstractIntegrationTest {

    @Test
    void roleBoundariesAreEnforced() throws Exception {
        Actor admin = createAdmin();
        Actor operator = createOperator(admin, "op@smartpark.test", "EMP-1");
        Actor customer = registerCustomer("c@smartpark.test");

        // anonymous
        mvc.perform(get("/api/parking/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/customers/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/public/availability")).andExpect(status().isOk());
        mvc.perform(get("/api/health")).andExpect(status().isOk());

        // customer: own area only
        mvc.perform(authGet("/api/parking/dashboard", customer.token())).andExpect(status().isForbidden());
        long ownCar = registerVehicle(customer, "PB11AA0001", "CAR");
        mvc.perform(authPost("/api/parking/entry", customer.token(), entryJson(ownCar)))
                .andExpect(status().isForbidden());
        mvc.perform(authGet("/api/parking/queue", customer.token())).andExpect(status().isForbidden());
        mvc.perform(authGet("/api/admin/users", customer.token())).andExpect(status().isForbidden());

        // operator: gate, not admin, not customer self-service
        mvc.perform(authGet("/api/parking/dashboard", operator.token())).andExpect(status().isOk());
        mvc.perform(authGet("/api/admin/users", operator.token())).andExpect(status().isForbidden());
        mvc.perform(authPut("/api/admin/tariffs/CAR", operator.token(), "{\"hourlyRate\":1.00}"))
                .andExpect(status().isForbidden());
        mvc.perform(authGet("/api/customers/me", operator.token())).andExpect(status().isForbidden());

        // admin: admin + gate
        mvc.perform(authGet("/api/admin/users", admin.token())).andExpect(status().isOk());
        mvc.perform(authGet("/api/parking/slots", admin.token())).andExpect(status().isOk());
    }

    @Test
    void customerCannotTouchAnotherCustomersVehicle() throws Exception {
        Actor alice = registerCustomer("alice@smartpark.test");
        Actor bob = registerCustomer("bob@smartpark.test");
        MvcResult r = mvc.perform(authPost("/api/customers/me/vehicles", alice.token(),
                "{\"plateNumber\":\"pb 11 ab 1234\",\"model\":\"Swift\",\"vehicleType\":\"CAR\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.plateNumber").value("PB11AB1234")).andReturn();
        Integer vehicleId = read(r, "$.id");

        mvc.perform(authDelete("/api/customers/me/vehicles/" + vehicleId, bob.token())).andExpect(status().isNotFound());
        mvc.perform(authGet("/api/customers/me/vehicles", bob.token())).andExpect(jsonPath("$.length()").value(0));
        // Bob cannot claim Alice's plate either.
        mvc.perform(authPost("/api/customers/me/vehicles", bob.token(),
                "{\"plateNumber\":\"PB11AB1234\",\"model\":\"Swift\",\"vehicleType\":\"CAR\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLATE_ALREADY_REGISTERED"));
    }

    @Test
    void invalidTokensAreRejectedWith401() throws Exception {
        Actor customer = registerCustomer("c@smartpark.test");
        mvc.perform(authGet("/api/auth/me", customer.token())).andExpect(status().isOk());

        mvc.perform(authGet("/api/auth/me", "not.a.jwt")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        String t = customer.token();
        String tampered = t.substring(0, t.length() - 2) + (t.endsWith("AA") ? "BB" : "AA");
        mvc.perform(authGet("/api/auth/me", tampered)).andExpect(status().isUnauthorized());
        // expired, and wrong issuer, both signed with the real key
        mvc.perform(authGet("/api/auth/me", forgeToken(customer.userId(), Instant.now().minus(1, ChronoUnit.MINUTES),
                "smartpark", "CUSTOMER"))).andExpect(status().isUnauthorized());
        mvc.perform(authGet("/api/auth/me", forgeToken(customer.userId(), Instant.now().plus(1, ChronoUnit.HOURS),
                "someone-else", "CUSTOMER"))).andExpect(status().isUnauthorized());
    }

    @Test
    void roleClaimInTokenIsIgnored() throws Exception {
        Actor customer = registerCustomer("c@smartpark.test");
        String forged = forgeToken(customer.userId(), Instant.now().plus(1, ChronoUnit.HOURS), "smartpark", "ADMIN");
        mvc.perform(authGet("/api/admin/users", forged)).andExpect(status().isForbidden());
    }
}

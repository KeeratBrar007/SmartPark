package com.personal.smartpark;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ParkingFlowTest extends AbstractIntegrationTest {

    private Actor admin;
    private Actor operator;
    private Actor customer;

    @BeforeEach
    void actors() throws Exception {
        admin = createAdmin();
        operator = createOperator(admin, "op@smartpark.test", "EMP-1");
        customer = registerCustomer("cust@smartpark.test");
    }

    @Test
    void entryAllocatesAMatchingSlotAndExitBillsAndFreesIt() throws Exception {
        long bike = registerVehicle(customer, "pb-11-aa-0001", "BIKE");
        MvcResult entry = mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(bike)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("PARKED"))
                .andExpect(jsonPath("$.session.plateNumber").value("PB11AA0001"))
                .andExpect(jsonPath("$.session.slotCode").value("C-01"))
                .andExpect(jsonPath("$.session.ownerName").value("Test Customer")).andReturn();
        assertThat(slotStatus("C-01")).isEqualTo("OCCUPIED");

        Integer sessionId = read(entry, "$.session.id");
        mvc.perform(authGet("/api/parking/sessions/" + sessionId + "/quote", operator.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.amount").value(20.00));

        mvc.perform(authPost("/api/parking/exit", operator.token(), exitJson("PB11AA0001", "UPI")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.amount").value(20.00))
                .andExpect(jsonPath("$.payment.method").value("UPI"));
        assertThat(slotStatus("C-01")).isEqualTo("AVAILABLE");
        mvc.perform(authPost("/api/parking/exit", operator.token(), exitJson("PB11AA0001", "CASH")))
                .andExpect(status().isNotFound());
    }

    @Test
    void gatePickerListsOnlyRegisteredVehiclesThatAreNotParked() throws Exception {
        long a = registerVehicle(customer, "PB11AA0002", "CAR");
        registerVehicle(customer, "PB11AA0003", "CAR");
        mvc.perform(authGet("/api/parking/vehicles/selectable", operator.token()))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(a))).andExpect(status().isCreated());
        mvc.perform(authGet("/api/parking/vehicles/selectable?search=aa0003", operator.token()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].ownerPhone").value("+919876543210"));
        mvc.perform(authGet("/api/parking/vehicles/selectable?search=aa0002", operator.token()))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(a)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VEHICLE_ALREADY_PARKED"));
    }

    @Test
    void unregisteredVehicleCannotEnter() throws Exception {
        // a legacy walk-in row from before V3 (no owner) cannot be inserted any more, so use an unknown id
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(999_999)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("VEHICLE_NOT_FOUND"));
        mvc.perform(authPost("/api/parking/entry", operator.token(), "{\"plateNumber\":\"PB11AA0009\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.vehicleId").exists());
    }

    @Test
    void chosenSlotMustBeFreeAndOfTheRightType() throws Exception {
        long suv = registerVehicle(customer, "PB11AA0004", "SUV");
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(suv, slotId("A-01"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SLOT_TYPE_MISMATCH"));
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(suv, slotId("B-02"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.session.slotCode").value("B-02"));
    }

    @Test
    void fullTypeQueuesTheVehicleAndQueuedVehiclesHavePriority() throws Exception {
        // only one TRUCK slot is seeded
        long t1 = registerVehicle(customer, "HR55TR0001", "TRUCK");
        long t2 = registerVehicle(customer, "HR55TR0002", "TRUCK");
        long t3 = registerVehicle(customer, "HR55TR0003", "TRUCK");
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t1))).andExpect(status().isCreated());

        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t2)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.outcome").value("QUEUED"))
                .andExpect(jsonPath("$.queueEntry.position").value(1));
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t3)))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.queueEntry.position").value(2));
        // trying again while waiting: still waiting, nothing duplicated
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t2)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_SLOT_AVAILABLE"));
        assertThat(count("SELECT count(*) FROM parking_queue WHERE status = 'WAITING'")).isEqualTo(2);

        // slot frees up: #2 cannot jump the line, #1 gets it
        mvc.perform(authPost("/api/parking/exit", operator.token(), exitJson("HR55TR0001", "CASH"))).andExpect(status().isOk());
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t3)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_YOUR_TURN"));
        // a brand-new arrival also queues behind the waiting vehicles instead of taking the free slot
        long t4 = registerVehicle(customer, "HR55TR0004", "TRUCK");
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t4)))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.queueEntry.position").value(3));

        long q1 = count("SELECT id FROM parking_queue WHERE vehicle_id = ? AND status = 'WAITING'", t2);
        mvc.perform(authPost("/api/parking/queue/" + q1 + "/admit", operator.token(), "{}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.session.plateNumber").value("HR55TR0002"));
        assertThat(jdbc.queryForObject("SELECT status FROM parking_queue WHERE id = ?", String.class, q1)).isEqualTo("ADMITTED");

        // the customer sees their remaining vehicles' positions
        mvc.perform(authGet("/api/customers/me/vehicles", customer.token()))
                .andExpect(jsonPath("$[?(@.plateNumber == 'HR55TR0003')].queuePosition").value(1))
                .andExpect(jsonPath("$[?(@.plateNumber == 'HR55TR0004')].queuePosition").value(2));
        mvc.perform(authGet("/api/parking/queue", operator.token())).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void waitingVehicleCanBeRemovedFromTheList() throws Exception {
        long t1 = registerVehicle(customer, "HR55TR0011", "TRUCK");
        long t2 = registerVehicle(customer, "HR55TR0012", "TRUCK");
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t1))).andExpect(status().isCreated());
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(t2))).andExpect(status().isAccepted());
        long q = count("SELECT id FROM parking_queue WHERE vehicle_id = ?", t2);
        mvc.perform(authDelete("/api/parking/queue/" + q, operator.token())).andExpect(status().isNoContent());
        mvc.perform(authDelete("/api/parking/queue/" + q, operator.token()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("QUEUE_ENTRY_CLOSED"));
    }

    @Test
    void concurrentEntriesNeverShareASlotAndOverflowIsQueued() throws Exception {
        List<Long> cars = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            cars.add(registerVehicle(customer, "PB10CC00" + i + "0", "CAR"));
        }
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (long id : cars) {
            tasks.add(() -> mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(id)))
                    .andReturn().getResponse().getStatus());
        }
        List<Integer> results = runConcurrently(tasks);
        // 5 CAR slots are seeded: exactly 5 parked, the 6th joins the waiting list
        assertThat(results.stream().filter(s -> s == 201).count()).isEqualTo(5);
        assertThat(results.stream().filter(s -> s == 202).count()).isEqualTo(1);
        assertThat(count("SELECT count(DISTINCT slot_id) FROM parking_sessions WHERE status = 'ACTIVE'")).isEqualTo(5);
        assertThat(count("SELECT count(*) FROM parking_queue WHERE status = 'WAITING'")).isEqualTo(1);
    }

    @Test
    void slotOccupancyCannotBeEditedByHand() throws Exception {
        long car = registerVehicle(customer, "PB11AA0005", "CAR");
        mvc.perform(authPatch("/api/admin/slots/" + slotId("A-01") + "/status", admin.token(), "{\"status\":\"OCCUPIED\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(car))).andExpect(status().isCreated());
        mvc.perform(authPatch("/api/admin/slots/" + slotId("A-01") + "/status", admin.token(),
                "{\"status\":\"OUT_OF_SERVICE\"}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_OCCUPIED"));
        mvc.perform(authDelete("/api/admin/slots/" + slotId("A-01"), admin.token()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SLOT_HAS_HISTORY"));
    }

    @Test
    void customerSeesOnlyTheirOwnHistory() throws Exception {
        Actor bob = registerCustomer("bob@smartpark.test");
        long car = registerVehicle(customer, "PB11AL1111", "CAR");
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(car))).andExpect(status().isCreated());
        mvc.perform(authGet("/api/customers/me/sessions", customer.token())).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(authGet("/api/customers/me/sessions", bob.token())).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(authGet("/api/customers/me/vehicles", customer.token())).andExpect(jsonPath("$[0].parked").value(true));
    }

    @Test
    void tariffChangeAppliesToTheNextExit() throws Exception {
        long car = registerVehicle(customer, "PB11AA0006", "CAR");
        mvc.perform(authPut("/api/admin/tariffs/CAR", admin.token(), "{\"hourlyRate\":75}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hourlyRate").value(75.00));
        mvc.perform(authPost("/api/parking/entry", operator.token(), entryJson(car))).andExpect(status().isCreated());
        mvc.perform(authPost("/api/parking/exit", operator.token(), exitJson("PB11AA0006", "CARD")))
                .andExpect(jsonPath("$.payment.amount").value(75.00));
    }
}

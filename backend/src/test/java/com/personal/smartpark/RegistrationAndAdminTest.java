package com.personal.smartpark;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RegistrationAndAdminTest extends AbstractIntegrationTest {

    @Test
    void customerIsActiveImmediatelyAndGetsAToken() throws Exception {
        mvc.perform(jsonPost("/api/auth/register", customerJson("c@smartpark.test")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("ACTIVE"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"));
    }

    @Test
    void roleAndStatusCannotBeMassAssigned() throws Exception {
        mvc.perform(jsonPost("/api/auth/register", """
                {"name":"Sneaky","email":"x@smartpark.test","password":"%s","phone":"+919876543210","role":"ADMIN"}"""
                .formatted(PASSWORD))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_REGISTRATION_FORBIDDEN"));
        mvc.perform(jsonPost("/api/auth/register", """
                {"name":"Sneaky","email":"y@smartpark.test","password":"%s","phone":"+919876543210","role":"CUSTOMER",
                 "grantedRole":"ADMIN","accountStatus":"ACTIVE"}""".formatted(PASSWORD)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.role").value("CUSTOMER"));
        assertThat(count("SELECT count(*) FROM users WHERE granted_role = 'ADMIN'")).isZero();
    }

    @Test
    void operatorMustBeApprovedBeforeLoggingIn() throws Exception {
        Actor admin = createAdmin();
        String reference = registerOperator("op@smartpark.test", "emp-77");

        mvc.perform(jsonPost("/api/auth/login", """
                {"email":"op@smartpark.test","password":"%s"}""".formatted(PASSWORD)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_PENDING_APPROVAL"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/auth/registration-status").param("reference", reference))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

        mvc.perform(authPatch("/api/admin/registration-requests/" + requestIdFor("op@smartpark.test") + "/approve",
                admin.token(), "{}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value("EMP-77"));

        String token = login("op@smartpark.test");
        mvc.perform(authGet("/api/parking/dashboard", token)).andExpect(status().isOk());
    }

    @Test
    void operatorApplicationRequiresEmployeeIdAndShift() throws Exception {
        mvc.perform(jsonPost("/api/auth/register", """
                {"name":"Op","email":"op2@smartpark.test","password":"%s","phone":"+919876543210","role":"OPERATOR"}"""
                .formatted(PASSWORD))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.employeeId").exists())
                .andExpect(jsonPath("$.fieldErrors.shift").exists());
        assertThat(count("SELECT count(*) FROM users")).isZero();
    }

    @Test
    void rejectedOperatorCannotLogIn() throws Exception {
        Actor admin = createAdmin();
        registerOperator("op@smartpark.test", "EMP-1");
        mvc.perform(authPatch("/api/admin/registration-requests/" + requestIdFor("op@smartpark.test") + "/reject",
                admin.token(), "{\"reason\":\"Unknown employee\"}")).andExpect(status().isOk());
        mvc.perform(jsonPost("/api/auth/login", """
                {"email":"op@smartpark.test","password":"%s"}""".formatted(PASSWORD)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_REJECTED"));
    }

    @Test
    void bootstrapNeedsTheSecretAndWorksOnlyOnce() throws Exception {
        mvc.perform(jsonPost("/api/auth/admin/bootstrap", adminJson("a@smartpark.test")))
                .andExpect(status().isForbidden());
        mvc.perform(jsonPost("/api/auth/admin/bootstrap", adminJson("a@smartpark.test"))
                .header("X-Bootstrap-Secret", "wrong-" + BOOTSTRAP_SECRET)).andExpect(status().isForbidden());
        createAdmin();
        mvc.perform(jsonPost("/api/auth/admin/bootstrap", adminJson("second@smartpark.test"))
                .header("X-Bootstrap-Secret", BOOTSTRAP_SECRET)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOTSTRAP_ALREADY_USED"));
        assertThat(count("SELECT count(*) FROM users WHERE granted_role = 'ADMIN'")).isEqualTo(1);
    }

    @Test
    void suspendedUserLosesAccessImmediately() throws Exception {
        Actor admin = createAdmin();
        Actor customer = registerCustomer("c@smartpark.test");
        mvc.perform(authGet("/api/customers/me", customer.token())).andExpect(status().isOk());

        mvc.perform(authPatch("/api/admin/users/" + customer.userId() + "/status", admin.token(),
                "{\"status\":\"SUSPENDED\"}")).andExpect(status().isOk());
        // Same, still-unexpired token: rejected because status is reloaded from the database on every request.
        mvc.perform(authGet("/api/customers/me", customer.token())).andExpect(status().isUnauthorized());
    }

    @Test
    void adminCannotSuspendThemselves() throws Exception {
        Actor admin = createAdmin();
        mvc.perform(authPatch("/api/admin/users/" + admin.userId() + "/status", admin.token(),
                "{\"status\":\"SUSPENDED\"}")).andExpect(status().isForbidden());
    }
}

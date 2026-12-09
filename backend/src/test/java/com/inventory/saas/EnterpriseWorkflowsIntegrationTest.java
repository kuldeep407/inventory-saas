package com.inventory.saas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.saas.payment.PaymentTransactionRepository;
import com.inventory.saas.payment.RazorpayGateway;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.mail.username=testmerchant@gmail.com",
        "spring.mail.password=test-app-password",
        "management.health.mail.enabled=false",
        "razorpay.key-id=rzp_test_integration",
        "razorpay.key-secret=rzp_secret_integration"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EnterpriseWorkflowsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentTransactionRepository transactionRepository;

    @MockBean
    private RazorpayGateway razorpayGateway;

    @MockBean
    private JavaMailSender mailSender;

    @BeforeEach
    void setupMocks() {
        when(razorpayGateway.isConfigured()).thenReturn(true);
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getDefaultInstance(new Properties())));
        doNothing().when(mailSender).send(any(MimeMessage.class));
    }

    @Test
    void signupEnforcesTwoRoles_DefaultsInrCurrency_AndRestrictsEmployeeEndpoints() throws Exception {
        for (String blockedRole : List.of("SUPER_ADMIN", "COMPANY_ADMIN", "MANAGER", "INVENTORY_MANAGER")) {
            String blockedPayload = objectMapper.writeValueAsString(Map.of(
                    "companyName", "Blocked Corp",
                    "firstName", "Bad",
                    "lastName", "Actor",
                    "email", "bad-" + UUID.randomUUID() + "@blocked.com",
                    "password", "Password123!",
                    "role", blockedRole
            ));

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(blockedPayload))
                    .andExpect(status().isBadRequest());
        }

        String empEmail = "emp-" + UUID.randomUUID() + "@acme.in";
        String empPayload = objectMapper.writeValueAsString(Map.of(
                "companyName", "Acme India Pvt Ltd",
                "firstName", "Maya",
                "lastName", "Lin",
                "email", empEmail,
                "password", "Password123!",
                "role", "EMPLOYEE"
        ));

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(empPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.currentRole").value("EMPLOYEE"))
                .andExpect(jsonPath("$.data.company.currency").value("INR"))
                .andReturn();

        String employeeToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", empEmail,
                                "password", "Password123!"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.currentRole").value("EMPLOYEE"))
                .andExpect(jsonPath("$.data.company.currency").value("INR"));

        mockMvc.perform(get("/api/analytics/dashboard?range=6M")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/products")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk());

        // EMPLOYEE denied on ADMIN endpoints
        mockMvc.perform(get("/api/employees")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/employees")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Sam",
                                "lastName", "Worker",
                                "email", "sam@acme.in",
                                "role", "EMPLOYEE"
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/reports/inventory-csv")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/audit-logs")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sku", "EMP-BLOCKED-01",
                                "name", "Blocked SKU",
                                "costPrice", 100.0,
                                "sellingPrice", 200.0
                        ))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRoleManagement_EnforcesLastAdminAndInvalidatesStaleTokens() throws Exception {
        String adminEmail = "admin-" + UUID.randomUUID() + "@tenant1.in";
        MvcResult adminReg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Tenant One India",
                                "firstName", "Alice",
                                "lastName", "Admin",
                                "email", adminEmail,
                                "password", "Password123!",
                                "role", "ADMIN"
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        String adminToken = objectMapper.readTree(adminReg.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        String staffEmail = "staff-" + UUID.randomUUID() + "@tenant1.in";
        MvcResult addEmpRes = mockMvc.perform(post("/api/employees")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Bob",
                                "lastName", "Staff",
                                "email", staffEmail,
                                "role", "EMPLOYEE"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("EMPLOYEE"))
                .andReturn();

        String bobMembershipId = objectMapper.readTree(addEmpRes.getResponse().getContentAsString())
                .path("data").path("membershipId").asText();

        MvcResult bobLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", staffEmail,
                                "password", "Password123!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String bobOldToken = objectMapper.readTree(bobLogin.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        // Admin promotes Bob to ADMIN (invalidates Bob's old token)
        mockMvc.perform(patch("/api/employees/" + bobMembershipId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        mockMvc.perform(get("/api/employees")
                        .header("Authorization", "Bearer " + bobOldToken))
                .andExpect(status().isForbidden());

        MvcResult listRes = mockMvc.perform(get("/api/employees")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode members = objectMapper.readTree(listRes.getResponse().getContentAsString()).path("data");
        String adminMembershipId = null;
        for (JsonNode m : members) {
            if (adminEmail.equals(m.path("email").asText())) {
                adminMembershipId = m.path("membershipId").asText();
            }
        }
        assertThat(adminMembershipId).isNotNull();

        mockMvc.perform(patch("/api/employees/" + adminMembershipId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "EMPLOYEE"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fullProcurementInrDashboardRangesAndDirectRazorpayApiVerificationWithoutWebhooks() throws Exception {
        String adminEmail = "ops-" + UUID.randomUUID() + "@global.in";
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Global Ops India",
                                "firstName", "Rohan",
                                "lastName", "Verma",
                                "email", adminEmail,
                                "password", "Password123!",
                                "role", "ADMIN"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        String staffEmail = "ops-staff-" + UUID.randomUUID() + "@global.in";
        mockMvc.perform(post("/api/employees")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Nina",
                                "lastName", "Clerk",
                                "email", staffEmail,
                                "role", "EMPLOYEE"
                        ))))
                .andExpect(status().isCreated());
        String empToken = objectMapper.readTree(
                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "email", staffEmail,
                                        "password", "Password123!"
                                ))))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        // Create Warehouse, Supplier, Customer
        MvcResult whRes = mockMvc.perform(post("/api/warehouses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Noida Hub",
                                "code", "WH-DEL-01",
                                "capacity", 5000
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String warehouseId = objectMapper.readTree(whRes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult supRes = mockMvc.perform(post("/api/suppliers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Bharat Suppliers",
                                "contactPerson", "Raj",
                                "email", "raj@bharatsupplier.in",
                                "paymentTerms", "NET 30"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult custRes = mockMvc.perform(post("/api/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Rachit Sharma",
                                "email", "rachit@example.in",
                                "phone", "+919876543210",
                                "address", "Sector 153, Noida"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String customerId = objectMapper.readTree(custRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // Create Product in INR with 18% GST and Available Stock = 25
        MvcResult prodRes = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sku", "PROD-INR-18",
                                "barcode", "8901234567890",
                                "name", "Industrial Router",
                                "costPrice", 100.00,
                                "sellingPrice", 200.00,
                                "taxPercent", 18.00,
                                "availableStock", 25,
                                "supplierId", supplierId
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.taxPercent").value(18.0))
                .andExpect(jsonPath("$.data.totalStock").value(25))
                .andExpect(jsonPath("$.data.availableStock").value(25))
                .andReturn();
        String productId = objectMapper.readTree(prodRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // Update product availableStock -> 0 updates available stock cleanly to 0 before PO receipt
        mockMvc.perform(put("/api/products/" + productId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sku", "PROD-INR-18",
                                "barcode", "8901234567890",
                                "name", "Industrial Router",
                                "costPrice", 100.00,
                                "sellingPrice", 200.00,
                                "taxPercent", 18.00,
                                "availableStock", 0,
                                "supplierId", supplierId
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableStock").value(0));

        // Purchase Order (DRAFT -> PENDING_APPROVAL -> APPROVED -> RECEIVED)
        MvcResult poRes = mockMvc.perform(post("/api/purchase-orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "supplierId", supplierId,
                                "warehouseId", warehouseId,
                                "items", List.of(Map.of(
                                        "productId", productId,
                                        "orderedQuantity", 10,
                                        "unitCost", 100.00,
                                        "taxPercent", 18.00
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.totalAmount").value(1180.0))
                .andReturn();
        JsonNode poData = objectMapper.readTree(poRes.getResponse().getContentAsString()).path("data");
        String poId = poData.path("id").asText();
        String poItemId = poData.path("items").get(0).path("id").asText();

        mockMvc.perform(post("/api/purchase-orders/" + poId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));

        mockMvc.perform(post("/api/purchase-orders/" + poId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        mockMvc.perform(post("/api/purchase-orders/" + poId + "/receive")
                        .header("Authorization", "Bearer " + empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "items", List.of(Map.of("itemId", poItemId, "quantityReceived", 10)),
                                "notes", "Dock verified"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RECEIVED"));

        // Verify INR CSV Exports
        MvcResult invCsvRes = mockMvc.perform(get("/api/analytics/reports/inventory-csv")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(invCsvRes.getResponse().getContentAsString())
                .contains("Unit Cost (INR),Selling Price (INR),Tax Percentage,Inventory Valuation (INR)")
                .contains("PROD-INR-18").contains("INR").contains("1000.00");

        // Create Sales Order: 2 x ₹200 + 18% GST ₹72 = ₹472.00
        MvcResult ordRes = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerId", customerId,
                                "warehouseId", warehouseId,
                                "items", List.of(Map.of("productId", productId, "quantity", 2))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAmount").value(472.0))
                .andExpect(jsonPath("$.data.paymentStatus").value("UNPAID"))
                .andReturn();
        String orderId = objectMapper.readTree(ordRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // Dashboard Date Ranges (6M, 1Y, 5Y)
        mockMvc.perform(get("/api/analytics/dashboard?range=6M")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.salesTrends.length()").value(6))
                .andExpect(jsonPath("$.data.salesTrends[5].sales").value(472.0));

        mockMvc.perform(get("/api/analytics/dashboard?range=1Y")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.salesTrends.length()").value(12))
                .andExpect(jsonPath("$.data.salesTrends[11].sales").value(472.0));

        mockMvc.perform(get("/api/analytics/dashboard?range=5Y")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.salesTrends.length()").value(5))
                .andExpect(jsonPath("$.data.salesTrends[4].sales").value(472.0));

        // EMPLOYEE cannot generate payment link -> 403 Forbidden
        mockMvc.perform(post("/api/orders/" + orderId + "/payment-link")
                        .header("Authorization", "Bearer " + empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sendEmail\":true}"))
                .andExpect(status().isForbidden());

        // ADMIN generates INR Payment Link + Gmail SMTP email
        when(razorpayGateway.createPaymentLink(any()))
                .thenReturn(new RazorpayGateway.CreateLinkResult(
                        "plink_inr_999",
                        "https://rzp.io/i/inr999",
                        "CREATED",
                        Instant.now().plus(7, ChronoUnit.DAYS)
                ));

        mockMvc.perform(post("/api/orders/" + orderId + "/payment-link")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sendEmail\":true,\"callbackUrl\":\"http://localhost:3000/payment-return?orderId=" + orderId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailSent").value(true))
                .andExpect(jsonPath("$.data.paymentLink.currency").value("INR"))
                .andExpect(jsonPath("$.data.paymentLink.shortUrl").value("https://rzp.io/i/inr999"));
        verify(mailSender, times(1)).send(any(MimeMessage.class));

        // Even if SMTP throws a timeout/connection error, the generated Payment Link MUST still persist & return
        doThrow(new org.springframework.mail.MailSendException("Couldn't connect to host, port: smtp.gmail.com, 587; Connect timed out"))
                .when(mailSender).send(any(MimeMessage.class));
        mockMvc.perform(post("/api/orders/" + orderId + "/payment-link")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sendEmail\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailSent").value(false))
                .andExpect(jsonPath("$.data.emailMessage").value(org.hamcrest.Matchers.containsString("Payment link generated")))
                .andExpect(jsonPath("$.data.paymentLink.shortUrl").value("https://rzp.io/i/inr999"));

        // 1. Direct API Verification with currency mismatch (USD instead of INR) must FAIL cleanly
        when(razorpayGateway.fetchPaymentLinkStatus("plink_inr_999"))
                .thenReturn(new RazorpayGateway.FetchLinkStatusResult(
                        "plink_inr_999",
                        "PAID",
                        47200L,
                        47200L,
                        "USD",
                        List.of(new RazorpayGateway.FetchedPaymentResult(
                                "pay_bad_curr", "order_rzp_1", "captured", 47200L, "USD", "card", true))
                ));

        mockMvc.perform(post("/api/orders/" + orderId + "/verify-payment-status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("currency mismatch")));

        // 2. Direct API Verification when still unpaid on Razorpay keeps order UNPAID
        when(razorpayGateway.fetchPaymentLinkStatus("plink_inr_999"))
                .thenReturn(new RazorpayGateway.FetchLinkStatusResult(
                        "plink_inr_999",
                        "CREATED",
                        47200L,
                        0L,
                        "INR",
                        List.of()
                ));

        mockMvc.perform(post("/api/orders/" + orderId + "/verify-payment-status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("UNPAID"));

        // 3. Customer returns from Razorpay -> Public verify endpoint checks Razorpay API directly (INR captured ₹472.00 = 47200 paise)
        when(razorpayGateway.fetchPaymentLinkStatus("plink_inr_999"))
                .thenReturn(new RazorpayGateway.FetchLinkStatusResult(
                        "plink_inr_999",
                        "PAID",
                        47200L,
                        47200L,
                        "INR",
                        List.of(new RazorpayGateway.FetchedPaymentResult(
                                "pay_inr_777", "order_rzp_777", "captured", 47200L, "INR", "upi", true))
                ));

        mockMvc.perform(post("/api/public/payments/verify-link")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId,
                                "razorpayPaymentLinkId", "plink_inr_999",
                                "razorpayPaymentId", "pay_inr_777"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.data.currency").value("INR"))
                .andExpect(jsonPath("$.data.amountPaid").value(472.0))
                .andExpect(jsonPath("$.data.remainingAmount").value(0.0));

        // 4. Duplicate API verification call -> Idempotent (still only 1 transaction)
        mockMvc.perform(post("/api/orders/" + orderId + "/verify-payment-status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.data.latestRazorpayPaymentId").value("pay_inr_777"));

        assertThat(transactionRepository.findByOrderIdOrderByPaidAtDesc(UUID.fromString(orderId))).hasSize(1);

        // 5. Already PAID order blocks creating new payment link
        mockMvc.perform(post("/api/orders/" + orderId + "/payment-link")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sendEmail\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This order is already fully paid."));
    }
}

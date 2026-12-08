package com.comp4348.store.orderinitiation;

import com.comp4348.store.PostgresTestConfiguration;
import com.comp4348.store.auth.*;
import com.comp4348.store.orderinitiation.domain.*;
import com.comp4348.store.orderinitiation.repository.*;
import com.comp4348.store.postdispatch.domain.Delivery;
import com.comp4348.store.postdispatch.domain.DeliveryStatus;
import com.comp4348.store.postdispatch.repository.DeliveryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.Map;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"store.processing.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false", "spring.rabbitmq.dynamic=false"})
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class StoreApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired OrderRepository orders;
    @Autowired ProductRepository products;
    @Autowired WarehouseRepository warehouses;
    @Autowired WarehouseStockRepository stocks;
    @Autowired DeliveryRepository deliveries;
    @Autowired PasswordEncoder encoder;
    @Autowired TransactionTemplate transaction;
    Product product;

    record BrowserSession(MockHttpSession session, String token, String header) { }

    @BeforeEach void seed() {
        transaction.executeWithoutResult(status -> {
            deliveries.deleteAll();
            orders.deleteAll();
            stocks.deleteAll();
            warehouses.deleteAll();
            products.deleteAll();
            product = products.save(new Product("Gadget", new BigDecimal("49.99")));
            stocks.save(new WarehouseStock(warehouses.save(new Warehouse("Sydney", "Broadway")), product, 10));
            stocks.save(new WarehouseStock(warehouses.save(new Warehouse("Melbourne", "Collins")), product, 10));
            if (users.findByUsername("other").isEmpty()) {
                AppUser other = new AppUser("other", encoder.encode("other-password"), "other@example.com");
                other.setBankAccountId("customer-2");
                users.save(other);
            }
        });
    }

    BrowserSession csrf(MockHttpSession session) throws Exception {
        var request = get("/api/auth/csrf");
        if (session != null) request.session(session);
        MvcResult result = mvc.perform(request).andExpect(status().isOk()).andReturn();
        JsonNode token = json.readTree(result.getResponse().getContentAsString());
        return new BrowserSession((MockHttpSession) result.getRequest().getSession(false),
                token.get("token").asText(), token.get("headerName").asText());
    }

    BrowserSession login(String username, String password) throws Exception {
        BrowserSession anonymous = csrf(null);
        String oldId = anonymous.session().getId();
        MvcResult result = mvc.perform(post("/api/auth/login").session(anonymous.session())
                        .header(anonymous.header(), anonymous.token()).contentType("application/json")
                        .content(json.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk()).andExpect(jsonPath("username").value(username))
                .andExpect(jsonPath("passwordHash").doesNotExist()).andReturn();
        MockHttpSession authenticated = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(authenticated, "Successful login should create a session");
        assertNotEquals(oldId, authenticated.getId(), "Login must rotate the session ID");
        return csrf(authenticated);
    }

    String checkout(int quantity) throws Exception {
        return json.writeValueAsString(Map.of("productId", product.getId(), "quantity", quantity,
                "deliveryAddress", "1 Test Street, Sydney"));
    }

    @Test void publicCatalogShowsAvailabilityAndMissingProductIs404() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].availableQuantity").value(20));
        mvc.perform(get("/api/products/" + product.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("price").value(49.99));
        mvc.perform(get("/api/products/999999999")).andExpect(status().isNotFound());
    }

    @Test void loginPersistsDatabaseIdentityAndLogoutInvalidatesIt() throws Exception {
        BrowserSession browser = login("customer", "COMP5348");
        mvc.perform(get("/api/auth/me").session(browser.session())).andExpect(status().isOk())
                .andExpect(jsonPath("username").value("customer"));
        mvc.perform(post("/api/auth/logout").session(browser.session()).header(browser.header(), browser.token()))
                .andExpect(status().isNoContent());
        assertTrue(browser.session().isInvalid());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test void invalidPasswordReturns401AndDoesNotAuthenticate() throws Exception {
        BrowserSession browser = csrf(null);
        mvc.perform(post("/api/auth/login").session(browser.session()).header(browser.header(), browser.token())
                        .contentType("application/json").content("{\"username\":\"customer\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(browser.session())).andExpect(status().isUnauthorized());
    }

    @Test void loginAndAuthenticatedWritesRequireCsrf() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("{\"username\":\"customer\",\"password\":\"COMP5348\"}"))
                .andExpect(status().isForbidden());
        BrowserSession browser = login("customer", "COMP5348");
        mvc.perform(post("/api/orders").session(browser.session()).contentType("application/json").content(checkout(1)))
                .andExpect(status().isForbidden());
        assertEquals(0, orders.count());
    }

    @Test void anonymousUserCannotPlaceOrReadOrdersEvenWithCsrf() throws Exception {
        BrowserSession browser = csrf(null);
        mvc.perform(post("/api/orders").session(browser.session()).header(browser.header(), browser.token())
                        .contentType("application/json").content(checkout(1)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
    }

    @Test void placementUsesAuthenticatedCustomerAndHidesOtherCustomersOrders() throws Exception {
        BrowserSession customer = login("customer", "COMP5348");
        String payload = json.writeValueAsString(Map.of("productId", product.getId(), "quantity", 15,
                "deliveryAddress", "1 Test Street, Sydney", "customerId", -1, "totalAmount", 0.01));
        MvcResult result = mvc.perform(post("/api/orders").session(customer.session()).header(customer.header(), customer.token())
                        .contentType("application/json").content(payload))
                .andExpect(status().isCreated()).andExpect(jsonPath("status").value("STOCK_RESERVED"))
                .andExpect(jsonPath("totalAmount").value(749.85))
                .andExpect(jsonPath("allocations.length()").value(2))
                .andExpect(jsonPath("customer").doesNotExist())
                .andExpect(jsonPath("customerBankAccountId").doesNotExist()).andReturn();
        Long id = json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        assertEquals("/api/orders/" + id, result.getResponse().getHeader("Location"));
        assertEquals(users.findByUsername("customer").orElseThrow().getId(), orders.findById(id).orElseThrow().getCustomer().getId());
        mvc.perform(get("/api/orders/" + id).session(customer.session())).andExpect(status().isOk());
        mvc.perform(get("/api/orders").session(customer.session())).andExpect(status().isOk())
                .andExpect(jsonPath("totalElements").value(1));
        BrowserSession other = login("other", "other-password");
        mvc.perform(get("/api/orders/" + id).session(other.session())).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders").session(other.session())).andExpect(status().isOk())
                .andExpect(jsonPath("totalElements").value(0));
    }

    @Test void orderDetailsIncludeTheLatestDeliveryStageForItsOwner() throws Exception {
        BrowserSession browser = login("customer", "COMP5348");
        MvcResult placed = mvc.perform(post("/api/orders").session(browser.session()).header(browser.header(), browser.token())
                        .contentType("application/json").content(checkout(1)))
                .andExpect(status().isCreated()).andReturn();
        Long id = json.readTree(placed.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/orders/" + id).session(browser.session()))
                .andExpect(status().isOk()).andExpect(jsonPath("deliveryStatus").value(nullValue()));

        Delivery delivery = new Delivery(orders.findById(id).orElseThrow());
        delivery.setStatus(DeliveryStatus.PICKED_UP);
        deliveries.save(delivery);

        mvc.perform(get("/api/orders/" + id).session(browser.session()))
                .andExpect(status().isOk()).andExpect(jsonPath("deliveryStatus").value("PICKED_UP"));
    }

    @Test void invalidRequestsAndStockConflictsHaveClearStatusCodes() throws Exception {
        BrowserSession browser = login("customer", "COMP5348");
        mvc.perform(post("/api/orders").session(browser.session()).header(browser.header(), browser.token())
                        .contentType("application/json").content(checkout(0))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders").session(browser.session()).header(browser.header(), browser.token())
                        .contentType("application/json").content(checkout(21))).andExpect(status().isConflict());
        mvc.perform(post("/api/orders").session(browser.session()).header(browser.header(), browser.token())
                        .contentType("application/json").content("{}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders").session(browser.session()).header(browser.header(), browser.token())
                        .contentType("application/json").content("{\"productId\":" + product.getId()
                                + ",\"quantity\":1.5,\"deliveryAddress\":\"Sydney\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders?size=101").session(browser.session())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders/not-a-number").session(browser.session())).andExpect(status().isBadRequest());
        assertEquals(0, orders.count());
        assertEquals(0, stocks.findByProductId(product.getId()).stream().mapToInt(WarehouseStock::getQuantityReserved).sum());
    }

    @Test void corsAllowsConfiguredFrontendAndRejectsUntrustedOrigin() throws Exception {
        mvc.perform(options("/api/orders").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-csrf-token"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/orders").header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }
}

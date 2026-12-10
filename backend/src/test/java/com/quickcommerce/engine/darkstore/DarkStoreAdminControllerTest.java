package com.quickcommerce.engine.darkstore;

import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.darkstore.model.Product;
import com.quickcommerce.engine.darkstore.repository.DarkStoreRepository;
import com.quickcommerce.engine.darkstore.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DarkStoreAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DarkStoreRepository darkStoreRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @Transactional
    @WithMockUser(roles = "SYSTEM_ADMIN")
    void systemAdminCanViewAllStoresAndProducts() throws Exception {
        DarkStore store = new DarkStore();
        store.setName("Central store");
        store.setLatitude(new BigDecimal("12.971600"));
        store.setLongitude(new BigDecimal("77.594600"));
        store.setDeliveryRadiusMeters(5000);
        store.setActive(true);
        darkStoreRepository.saveAndFlush(store);

        Product product = new Product();
        product.setDarkStore(store);
        product.setName("Apples");
        product.setOnHandQuantity(8);
        product.setReservedQuantity(2);
        product.setPrice(40.0);
        product.setActive(true);
        productRepository.saveAndFlush(product);

        mockMvc.perform(get("/api/dark-stores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(store.getId()))
                .andExpect(jsonPath("$[0].name").value("Central store"));

        mockMvc.perform(get("/api/dark-stores/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].darkStoreId").value(store.getId()))
                .andExpect(jsonPath("$[0].darkStoreName").value("Central store"))
                .andExpect(jsonPath("$[0].onHandQuantity").value(8))
                .andExpect(jsonPath("$[0].reservedQuantity").value(2));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotViewAdminStores() throws Exception {
        mockMvc.perform(get("/api/dark-stores"))
                .andExpect(status().isForbidden());
    }
}

package com.lazurde.einvoice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PlatformTest {
    @Autowired MockMvc mvc;
    @Test void statusNeverClaimsCompliance() throws Exception {
        mvc.perform(get("/api/v1/platform/status")).andExpect(status().isOk())
            .andExpect(jsonPath("$.regulatoryStatus").value("NOT_VALIDATED"))
            .andExpect(jsonPath("$.submissionsEnabled").value(false));
    }
    @Test void unknownRoutesAreProtected() throws Exception {
        mvc.perform(get("/api/v1/invoices")).andExpect(status().isForbidden());
    }
    @Test void apiContractIsGenerated() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/v1/platform/status'].get").exists());
    }
    @Test void healthIsAvailable() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}

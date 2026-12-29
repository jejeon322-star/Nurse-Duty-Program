package kr.dutyon.check;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:webtest")
@AutoConfigureMockMvc
class WebTest {
    @Autowired MockMvc mvc;

    @Test void uploadRoundTrip() throws Exception {
        byte[] bytes=mvc.perform(get("/api/template?demo=true")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        mvc.perform(multipart("/api/audit").file("file",bytes)).andExpect(status().isOk())
            .andExpect(jsonPath("$.staff.length()").value(23)).andExpect(jsonPath("$.findings").isEmpty());
        mvc.perform(multipart("/api/audit").file("file",new byte[]{1})).andExpect(status().isBadRequest());
    }

    @Test void consentRequired() throws Exception {
        String body="""
            {"participant":"12345678-abcd-abcd-abcd-123456789012","a":"DDEEOODDEEOOOO","b":"EEDDOOEEDDOOOO","choice":"TIE","reason":"rest","consent":false}
            """;
        mvc.perform(post("/api/vote").contentType("application/json").content(body)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/votes")).andExpect(content().string("participant,a,b,choice,reason\n"));
        mvc.perform(post("/api/vote").contentType("application/json").content(body.replace("false","true"))).andExpect(status().isOk());
        mvc.perform(get("/api/votes")).andExpect(content().string(containsString(",TIE,rest")));
    }
}

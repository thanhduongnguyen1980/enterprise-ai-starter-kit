package com.enterprise.tfx.common.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.tfx.common.config.JacksonConfig;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.SecurityConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = GlobalExceptionHandlerControllerTest.TestProbeController.class)
@Import({
        GlobalExceptionHandlerControllerTest.TestProbeController.class,
        GlobalExceptionHandler.class,
        ProblemDetailFactory.class,
        TraceCorrelationFilter.class,
        SecurityConfig.class,
        JacksonConfig.class
})
class GlobalExceptionHandlerControllerTest {

    private static final String SAMPLE_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String SAMPLE_TRACEPARENT = "00-" + SAMPLE_TRACE_ID + "-00f067aa0ba902b7-01";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedRequestReturnsRfc7807UnauthorizedWithTraceId() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/forbidden-scope")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(TraceCorrelationFilter.RESPONSE_TRACE_ID_HEADER, SAMPLE_TRACE_ID))
                .andExpect(jsonPath("$.errorCode").value("AUTH_INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @WithMockUser
    void validationFailureReturnsFieldErrorsInRfc7807Format() throws Exception {
        mockMvc.perform(post("/api/v1/test-probe/validate")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currencyPair\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://errors.enterprise.internal/validation-failed"))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID))
                .andExpect(jsonPath("$.errors[0].field").value("currencyPair"));
    }

    @Test
    @WithMockUser
    void forbiddenScopeExceptionReturns403WithStandardErrorCode() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/forbidden-scope")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_DESK_SCOPE"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID));
    }

    @Test
    @WithMockUser
    void moduleSpecificErrorCodeMapsCleanlyToRfc7807() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/module-conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_CONFLICT"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    @WithMockUser
    void unexpectedExceptionNeverLeaksSqlOrStackTrace() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/crash")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID))
                .andExpect(content().string(not(containsString("SELECT"))))
                .andExpect(content().string(not(containsString("RuntimeException"))));
    }

    @RestController
    @RequestMapping("/api/v1/test-probe")
    static class TestProbeController {

        @PostMapping("/validate")
        String validate(@Valid @RequestBody SamplePayload payload) {
            return payload.currencyPair();
        }

        @GetMapping("/forbidden-scope")
        String forbiddenScope() {
            throw new ForbiddenScopeException("Resource is outside assigned desk scope.");
        }

        @GetMapping("/module-conflict")
        String moduleConflict() {
            ErrorCode sampleModuleError = new ErrorCode() {
                @Override
                public String code() {
                    return "IDEMPOTENCY_CONFLICT";
                }

                @Override
                public String typeUri() {
                    return "https://errors.enterprise.internal/idempotency-conflict";
                }

                @Override
                public String defaultTitle() {
                    return "Idempotency Conflict";
                }
            };
            throw new DomainException(HttpStatus.CONFLICT, sampleModuleError, "Idempotency key reused with different body.");
        }

        @GetMapping("/crash")
        String crash() {
            throw new RuntimeException("Simulated JDBC failure: SELECT * FROM users");
        }
    }

    record SamplePayload(@NotBlank String currencyPair) {
    }
}

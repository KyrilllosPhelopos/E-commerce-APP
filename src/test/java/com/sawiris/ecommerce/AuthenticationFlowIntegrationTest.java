package com.sawiris.ecommerce;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * End-to-end check of the JWT flow: register, log in, then call a protected endpoint.
 */
@AutoConfigureMockMvc
class AuthenticationFlowIntegrationTest extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void protectedEndpointRejectsAnonymousRequests() throws Exception {
		mockMvc.perform(get("/api/brands"))
				.andExpect(status().is4xxClientError());
	}

	@Test
	void requestWithInvalidTokenIsRejected() throws Exception {
		mockMvc.perform(get("/api/brands").header("Authorization", "Bearer not-a-real-token"))
				.andExpect(status().is4xxClientError());
	}

	@Test
	void registeredUserCanLogInAndCallProtectedEndpoint() throws Exception {
		Map<String, Object> register = Map.of(
				"firstname", "Jane",
				"lastname", "Doe",
				"email", "jane.doe@example.com",
				"password", "S3cret-pass",
				"role", "USER",
				"phone", "0100000000",
				"address", "1 Test Street");

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(register)))
				.andExpect(status().isOk());

		String body = mockMvc.perform(post("/api/auth/authenticate")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"email", "jane.doe@example.com",
								"password", "S3cret-pass"))))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		JsonNode json = objectMapper.readTree(body);
		String token = json.get("token").asText();
		assertThat(token).isNotBlank();

		mockMvc.perform(get("/api/brands").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
	}

	@Test
	void registerWithMissingFieldsReturnsBadRequest() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"not-an-email\"}"))
				.andExpect(status().isBadRequest());
	}
}

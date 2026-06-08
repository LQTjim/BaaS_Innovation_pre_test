package com.baasinnovation.pretest.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.baasinnovation.pretest.dto.CreateProductRequest;

public class ProductTestClient {

	private final MockMvc mockMvc;

	private final ObjectMapper objectMapper;

	public ProductTestClient(MockMvc mockMvc, ObjectMapper objectMapper) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
	}

	public Long createAndReturnId(String adminToken, String name, String price, int stockQuantity) throws Exception {
		CreateProductRequest request = new CreateProductRequest(
				name,
				null,
				new BigDecimal(price),
				stockQuantity);
		return createAndReturnId(adminToken, objectMapper.writeValueAsString(request));
	}

	public Long createAndReturnId(String adminToken, String requestBody) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/admin/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestBody))
				.andExpect(status().isCreated())
				.andReturn();

		return objectMapper.readTree(result.getResponse().getContentAsString())
				.get("id")
				.asLong();
	}

}

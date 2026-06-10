package com.baasinnovation.pretest.entity;

import java.time.Instant;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_audit_logs")
public class ProductAuditLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "product_id", nullable = false)
	private Long productId;

	@Column(name = "actor_username", nullable = false, length = 100)
	private String actorUsername;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 40)
	private ProductAuditAction action;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private Map<String, Object> changes;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected ProductAuditLog() {
	}

	public ProductAuditLog(Long productId,
			String actorUsername,
			ProductAuditAction action,
			Map<String, Object> changes) {
		this.productId = productId;
		this.actorUsername = actorUsername;
		this.action = action;
		this.changes = changes;
	}

	public Long getId() {
		return id;
	}

	public Long getProductId() {
		return productId;
	}

	public String getActorUsername() {
		return actorUsername;
	}

	public ProductAuditAction getAction() {
		return action;
	}

	public Map<String, Object> getChanges() {
		return changes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	@PrePersist
	void prePersist() {
		createdAt = Instant.now();
	}

}

package com.baasinnovation.pretest.repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.ParameterExpression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.baasinnovation.pretest.entity.Product;
import com.baasinnovation.pretest.model.ProductSearchCriteria;
import com.baasinnovation.pretest.model.ProductSort;

@Repository
public class ProductSearchRepository {

	private static final char LIKE_ESCAPE = '\\';

	private static final String PARAM_KEYWORD_PATTERN = "keywordPattern";

	private static final String PARAM_MIN_PRICE = "minPrice";

	private static final String PARAM_MAX_PRICE = "maxPrice";

	private static final String PARAM_LIMIT = "limit";

	@PersistenceContext
	private EntityManager entityManager;

	private final NamedParameterJdbcTemplate jdbcTemplate;

	public ProductSearchRepository(NamedParameterJdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public List<Product> search(ProductSearchCriteria criteria) {
		CriteriaBuilder criteriaBuilder = entityManager.getCriteriaBuilder();
		CriteriaQuery<Product> query = criteriaBuilder.createQuery(Product.class);
		Root<Product> product = query.from(Product.class);
		Map<String, Object> parameters = new LinkedHashMap<>();

		query.select(product)
				.where(buildPredicates(criteriaBuilder, product, criteria, parameters))
				.orderBy(buildOrders(criteriaBuilder, product, criteria.sort()));

		TypedQuery<Product> typedQuery = entityManager.createQuery(query)
				.setFirstResult((criteria.page() - 1) * criteria.size())
				.setMaxResults(criteria.size());
		bindParameters(typedQuery, parameters);
		return typedQuery.getResultList();
	}

	public long countUpTo(ProductSearchCriteria criteria, int limit) {
		StringBuilder whereSql = new StringBuilder("WHERE deleted = FALSE");
		MapSqlParameterSource parameters = new MapSqlParameterSource(PARAM_LIMIT, limit);
		appendSearchFilters(whereSql, parameters, criteria);

		String sql = """
				SELECT COUNT(*)
				FROM (
				    SELECT 1
				    FROM products
				    %s
				    LIMIT :%s
				) counted_products
				""".formatted(whereSql, PARAM_LIMIT);

		Long count = jdbcTemplate.queryForObject(sql, parameters, Long.class);
		return count == null ? 0 : count;
	}

	private Predicate[] buildPredicates(CriteriaBuilder criteriaBuilder,
			Root<Product> product,
			ProductSearchCriteria criteria,
			Map<String, Object> parameters) {
		List<Predicate> predicates = new ArrayList<>();
		predicates.add(criteriaBuilder.isFalse(product.get("deleted")));

		if (criteria.hasKeyword()) {
			ParameterExpression<String> keywordPattern = criteriaBuilder.parameter(String.class, PARAM_KEYWORD_PATTERN);
			predicates.add(criteriaBuilder.like(
					criteriaBuilder.lower(product.get("name")),
					keywordPattern,
					LIKE_ESCAPE));
			parameters.put(PARAM_KEYWORD_PATTERN, "%" + escapeLike(criteria.keyword().toLowerCase(Locale.ROOT)) + "%");
		}
		if (criteria.minPrice() != null) {
			ParameterExpression<BigDecimal> minPrice = criteriaBuilder.parameter(BigDecimal.class, PARAM_MIN_PRICE);
			predicates.add(criteriaBuilder.greaterThanOrEqualTo(product.get("price"), minPrice));
			parameters.put(PARAM_MIN_PRICE, criteria.minPrice());
		}
		if (criteria.maxPrice() != null) {
			ParameterExpression<BigDecimal> maxPrice = criteriaBuilder.parameter(BigDecimal.class, PARAM_MAX_PRICE);
			predicates.add(criteriaBuilder.lessThanOrEqualTo(product.get("price"), maxPrice));
			parameters.put(PARAM_MAX_PRICE, criteria.maxPrice());
		}
		if (criteria.inStockOnly()) {
			predicates.add(criteriaBuilder.greaterThan(product.get("stockQuantity"), 0));
		}

		return predicates.toArray(Predicate[]::new);
	}

	private List<Order> buildOrders(CriteriaBuilder criteriaBuilder, Root<Product> product, ProductSort sort) {
		Expression<?> primarySort = switch (sort) {
			case CREATED_DESC, CREATED_ASC -> product.get("createdAt");
			case PRICE_DESC, PRICE_ASC -> product.get("price");
		};
		Expression<Long> id = product.get("id");
		/**
 		* 建立排序條件。
 		*
 		* 當 createdAt 或 price 相同時，以 id 作為第二排序欄位，
 		* 避免分頁結果不穩定。
 		*
 		* 第二排序欄位與主排序欄位保持相同方向，
 		* 讓 PostgreSQL 可以利用 composite index 的
 		* forward/backward scan，避免額外排序。
 		*/
		return switch (sort) {
			case CREATED_DESC, PRICE_DESC -> List.of(criteriaBuilder.desc(primarySort), criteriaBuilder.desc(id));
			case CREATED_ASC, PRICE_ASC -> List.of(criteriaBuilder.asc(primarySort), criteriaBuilder.asc(id));
		};
	}

	private void bindParameters(Query query, Map<String, Object> parameters) {
		parameters.forEach(query::setParameter);
	}

	private void appendSearchFilters(StringBuilder whereSql,
			MapSqlParameterSource parameters,
			ProductSearchCriteria criteria) {
		if (criteria.hasKeyword()) {
			whereSql.append(" AND LOWER(name) LIKE :")
					.append(PARAM_KEYWORD_PATTERN)
					.append(" ESCAPE '\\'");
			parameters.addValue(PARAM_KEYWORD_PATTERN,
					"%" + escapeLike(criteria.keyword().toLowerCase(Locale.ROOT)) + "%");
		}
		if (criteria.minPrice() != null) {
			whereSql.append(" AND price >= :").append(PARAM_MIN_PRICE);
			parameters.addValue(PARAM_MIN_PRICE, criteria.minPrice());
		}
		if (criteria.maxPrice() != null) {
			whereSql.append(" AND price <= :").append(PARAM_MAX_PRICE);
			parameters.addValue(PARAM_MAX_PRICE, criteria.maxPrice());
		}
		if (criteria.inStockOnly()) {
			whereSql.append(" AND stock_quantity > 0");
		}
	}

	private String escapeLike(String value) {
		return value
				.replace("\\", "\\\\")
				.replace("%", "\\%")
				.replace("_", "\\_");
	}

}

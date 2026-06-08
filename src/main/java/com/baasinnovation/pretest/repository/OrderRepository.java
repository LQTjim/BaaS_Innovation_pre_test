package com.baasinnovation.pretest.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.baasinnovation.pretest.entity.CustomerOrder;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
}

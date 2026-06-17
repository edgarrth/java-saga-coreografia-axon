package com.edgarrt.poc.payments.infrastructure.persistence.repository;

import com.edgarrt.poc.payments.infrastructure.persistence.entity.PaymentView;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentViewRepository extends JpaRepository<PaymentView, String> {}

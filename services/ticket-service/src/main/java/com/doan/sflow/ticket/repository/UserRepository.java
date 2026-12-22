package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {}

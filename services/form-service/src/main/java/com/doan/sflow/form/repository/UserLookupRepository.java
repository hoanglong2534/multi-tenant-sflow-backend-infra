package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserLookupRepository extends JpaRepository<User, Long> {

  @Query("select u.fullName from User u where u.id = :id")
  String findFullNameById(@Param("id") Long id);
}

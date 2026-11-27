package com.personal.smartpark.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.OperatorProfile;

@Repository
public interface OperatorProfileRepo extends JpaRepository<OperatorProfile, Long> {

    boolean existsByEmployeeId(String employeeId);

    Optional<OperatorProfile> findByUserId(Long userId);

    List<OperatorProfile> findByUserIdIn(Collection<Long> userIds);
}

package com.personal.smartpark.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.StaffMember;

@Repository
public interface StaffMemberRepo extends JpaRepository<StaffMember, Long> {

    List<StaffMember> findAllByOrderByNameAsc();
}

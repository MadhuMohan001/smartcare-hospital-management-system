package com.smartcare.repository;

import com.smartcare.entity.Doctor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    Optional<Doctor> findByUser_Id(Long userId);

    Page<Doctor> findByDepartment_Id(Long departmentId, Pageable pageable);

    Page<Doctor> findByAvailableTrue(Pageable pageable);

    Page<Doctor> findByDepartment_IdAndAvailableTrue(Long departmentId, Pageable pageable);
}

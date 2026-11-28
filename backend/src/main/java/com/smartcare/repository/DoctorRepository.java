package com.smartcare.repository;

import com.smartcare.entity.Doctor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import jakarta.persistence.LockModeType;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    Optional<Doctor> findByUser_Id(Long userId);

    Optional<Doctor> findByUser_Email(String email);

    Page<Doctor> findByDepartment_Id(Long departmentId, Pageable pageable);

    Page<Doctor> findByAvailableTrue(Pageable pageable);

    Page<Doctor> findByDepartment_IdAndAvailableTrue(Long departmentId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select d from Doctor d
            where d.available = true
              and d.user.active = true
              and d.department.active = true
            """)
    Page<Doctor> findActiveDoctors(Pageable pageable);

    @Query("""
            select d from Doctor d
            where d.id = :id
              and d.available = true
              and d.user.active = true
              and d.department.active = true
            """)
    Optional<Doctor> findActiveDoctorById(@Param("id") Long id);

    @Query("""
            select d from Doctor d
            where d.department.id = :departmentId
              and d.available = true
              and d.user.active = true
              and d.department.active = true
            """)
    Page<Doctor> findActiveDoctorsByDepartmentId(
            @Param("departmentId") Long departmentId,
            Pageable pageable
    );

    @Query("""
            select d from Doctor d
            where d.available = true
              and d.user.active = true
              and d.department.active = true
              and (:name is null or lower(d.user.fullName) like lower(concat('%', :name, '%')))
              and (:departmentId is null or d.department.id = :departmentId)
            """)
    Page<Doctor> searchActiveDoctors(
            @Param("name") String name,
            @Param("departmentId") Long departmentId,
            Pageable pageable
    );
}

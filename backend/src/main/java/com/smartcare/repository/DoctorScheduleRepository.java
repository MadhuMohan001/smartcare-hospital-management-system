package com.smartcare.repository;

import com.smartcare.entity.DoctorSchedule;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, Long> {

    List<DoctorSchedule> findByDoctor_Id(Long doctorId);

    List<DoctorSchedule> findByDoctor_IdAndDayOfWeekAndActiveTrue(Long doctorId, DayOfWeek dayOfWeek);

    List<DoctorSchedule> findByDoctor_IdAndActiveTrue(Long doctorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from DoctorSchedule s
            where s.doctor.id = :doctorId
              and s.dayOfWeek = :dayOfWeek
              and s.active = true
            """)
    List<DoctorSchedule> findActiveSchedulesForUpdate(
            @Param("doctorId") Long doctorId,
            @Param("dayOfWeek") DayOfWeek dayOfWeek
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from DoctorSchedule s
            where s.doctor.id = :doctorId
              and s.dayOfWeek = :dayOfWeek
              and s.active = true
              and s.startTime < :endTime
              and s.endTime > :startTime
            """)
    List<DoctorSchedule> findActiveOverlappingSchedulesForUpdate(
            @Param("doctorId") Long doctorId,
            @Param("dayOfWeek") DayOfWeek dayOfWeek,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from DoctorSchedule s
            where s.doctor.id = :doctorId
              and s.dayOfWeek = :dayOfWeek
              and s.active = true
              and s.id <> :excludeId
              and s.startTime < :endTime
              and s.endTime > :startTime
            """)
    List<DoctorSchedule> findActiveOverlappingSchedulesForUpdateExcluding(
            @Param("doctorId") Long doctorId,
            @Param("dayOfWeek") DayOfWeek dayOfWeek,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("excludeId") Long excludeId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from DoctorSchedule s where s.id = :id")
    Optional<DoctorSchedule> findByIdForUpdate(@Param("id") Long id);
}

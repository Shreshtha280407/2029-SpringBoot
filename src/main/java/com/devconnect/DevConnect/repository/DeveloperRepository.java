package com.devconnect.DevConnect.repository;

import com.devconnect.DevConnect.model.Developer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeveloperRepository extends JpaRepository<Developer, Long> {
    boolean existsByEmailOrPhoneNumber(String email, String phoneNumber);

    @Query("""
            select count(d) > 0 from Developer d
            where d.developerId <> :id and (d.email = :email or d.phoneNumber = :phone)
            """)
    boolean existsWithOtherId(@Param("id") Long id, @Param("email") String email, @Param("phone") String phone);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Developer> findLockedByDeveloperId(Long id);

    @Query("""
            select distinct d from Developer d join d.skills s
            where lower(s.name) = lower(:skillName)
            order by d.developerId
            """)
    List<Developer> findBySkillName(@Param("skillName") String skillName);
}

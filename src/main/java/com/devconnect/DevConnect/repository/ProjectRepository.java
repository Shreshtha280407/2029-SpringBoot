package com.devconnect.DevConnect.repository;

import com.devconnect.DevConnect.model.Project;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findLockedByProjectId(Long id);

    @Query("""
            select distinct p from Project p join p.techStack s
            where lower(s.name) = lower(:skillName)
            order by p.projectId
            """)
    List<Project> findBySkillName(@Param("skillName") String skillName);

    @Query("""
            select p from Project p
            where p.owner.developerId = :id or exists (
                select 1 from ProjectMember m where m.project = p and m.developer.developerId = :id
            )
            order by p.projectId
            """)
    List<Project> findByDeveloperId(@Param("id") Long id);
}

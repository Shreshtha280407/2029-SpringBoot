package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.SkillRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
class SkillResolver {
    private final SkillRepository repository;

    SkillResolver(SkillRepository repository) {
        this.repository = repository;
    }

    List<Skill> resolve(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> distinctIds = ids.stream().distinct().sorted().toList();
        Map<Long, Skill> skillsById = repository.findAllById(distinctIds).stream()
                .collect(Collectors.toMap(Skill::getId, Function.identity()));
        return distinctIds.stream().map(id -> {
            Skill skill = skillsById.get(id);
            if (skill == null) {
                throw new ResourceNotFoundException("Skill", "id", id);
            }
            return skill;
        }).toList();
    }
}

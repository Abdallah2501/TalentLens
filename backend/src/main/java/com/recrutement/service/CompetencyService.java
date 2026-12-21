package com.recrutement.service;

import com.recrutement.entity.Competency;
import com.recrutement.exception.ApiException;
import com.recrutement.repository.CompetencyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CompetencyService {
    private final CompetencyRepository competencies;

    @Transactional
    public Set<Competency> resolveNames(Collection<String> values) {
        Map<String, String> names = new LinkedHashMap<>();
        if (values != null) {
            if (values.stream().anyMatch(v -> v != null && v.trim().length() > 200)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Une compétence ne peut pas dépasser 200 caractères");
            }
            values.stream().filter(v -> v != null && !v.isBlank()).map(String::trim)
                    .forEach(v -> names.putIfAbsent(v.toLowerCase(Locale.ROOT), v));
        }

        Map<String, Competency> found = new LinkedHashMap<>();
        competencies.findByNameIgnoreCaseIn(names.values()).forEach(c ->
                found.put(c.getName().toLowerCase(Locale.ROOT), c));
        names.forEach((key, name) -> found.computeIfAbsent(key, ignored -> competencies.save(new Competency(name))));
        return new LinkedHashSet<>(found.values());
    }
}

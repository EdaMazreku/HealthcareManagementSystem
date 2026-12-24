package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Specialty;
import com.healthcare.healthcare_management_system.repository.SpecialtyRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class SpecialtyService {

    private final SpecialtyRepository specialtyRepository;

    public SpecialtyService(SpecialtyRepository specialtyRepository) {
        this.specialtyRepository = specialtyRepository;
    }

    @Transactional(readOnly = true)
    public List<Specialty> getAllSpecialties() {
        return specialtyRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Specialty> getSpecialtyById(Long id) {

        if (id == null) {
            return Optional.empty();
        }

        return specialtyRepository.findById(id);
    }

    // Create a new specialty.
    @Transactional
    public Specialty saveSpecialty(Specialty specialty) {

        validateSpecialty(specialty);

        String name = normalizeName(specialty.getName());

        if (specialtyRepository.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException(
                    "This specialty already exists.");
        }

        specialty.setName(name);
        specialty.setDescription(
                normalizeDescription(specialty.getDescription()));

        return specialtyRepository.save(specialty);
    }

    // Update an existing specialty.
    @Transactional
    public Specialty updateSpecialty(
            Long id,
            Specialty updatedSpecialty) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Specialty ID is required.");
        }

        validateSpecialty(updatedSpecialty);

        Specialty existing = specialtyRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Specialty not found with ID: " + id));

        String name = normalizeName(updatedSpecialty.getName());

        if (specialtyRepository.existsByNameIgnoreCaseAndIdNot(
                name, id)) {

            throw new IllegalArgumentException(
                    "This specialty name is already used.");
        }

        existing.setName(name);

        existing.setDescription(
                normalizeDescription(updatedSpecialty.getDescription()));

        existing.setActive(updatedSpecialty.isActive());

        return specialtyRepository.save(existing);
    }

    // Deactivate instead of physically deleting a specialty.
    @Transactional
    public void deleteSpecialty(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Specialty ID is required.");
        }

        Specialty specialty = specialtyRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Specialty not found with ID: " + id));

        specialty.setActive(false);

        specialtyRepository.save(specialty);
    }

    // Validate specialty information.
    private void validateSpecialty(Specialty specialty) {

        if (specialty == null) {
            throw new IllegalArgumentException(
                    "Specialty information is required.");
        }

        if (specialty.getName() == null ||
                specialty.getName().isBlank()) {

            throw new IllegalArgumentException(
                    "Specialty name is required.");
        }

        if (specialty.getName().trim().length() > 100) {
            throw new IllegalArgumentException(
                    "Specialty name cannot exceed 100 characters.");
        }

        if (specialty.getDescription() != null &&
                specialty.getDescription().trim().length() > 500) {

            throw new IllegalArgumentException(
                    "Specialty description cannot exceed 500 characters.");
        }
    }

    // Normalize specialty name.
    private String normalizeName(String name) {

        if (name == null) {
            throw new IllegalArgumentException(
                    "Specialty name is required.");
        }

        return name.trim().replaceAll("\\s+", " ");
    }

    // Normalize optional description.
    private String normalizeDescription(String description) {

        if (description == null || description.isBlank()) {
            return null;
        }

        return description.trim();
    }

    @Transactional(readOnly = true)
    public List<Specialty> getActiveSpecialties() {
        return specialtyRepository.findByActiveTrue();
    }
}

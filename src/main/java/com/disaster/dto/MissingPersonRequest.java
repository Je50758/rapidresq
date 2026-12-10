package com.disaster.dto;

import com.disaster.models.Gender;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class MissingPersonRequest {

    @NotBlank(message = "Name is required.")
    @Size(max = 120, message = "Name must not exceed 120 characters.")
    private String fullName;

    @Min(value = 0, message = "Age cannot be negative.")
    @Max(value = 120, message = "Age must be 120 or less.")
    private Integer age;

    @NotNull(message = "Gender is required.")
    private Gender gender;

    @Size(max = 1000, message = "Description must not exceed 1000 characters.")
    private String description;

    @NotBlank(message = "Last seen location is required.")
    @Size(max = 255, message = "Location must not exceed 255 characters.")
    private String lastSeenLocation;

    private LocalDate lastSeenAt;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public Gender getGender() { return gender; }
    public void setGender(Gender gender) { this.gender = gender; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLastSeenLocation() { return lastSeenLocation; }
    public void setLastSeenLocation(String lastSeenLocation) { this.lastSeenLocation = lastSeenLocation; }
    public LocalDate getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(LocalDate lastSeenAt) { this.lastSeenAt = lastSeenAt; }
}

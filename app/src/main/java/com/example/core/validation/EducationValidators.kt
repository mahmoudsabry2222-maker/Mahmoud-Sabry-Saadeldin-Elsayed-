package com.example.core.validation

import com.example.core.location.GeoUtils
import com.example.models.MentorshipArea
import com.example.models.MentorshipRequestStatus
import com.example.models.Training
import com.example.models.TrainingFormat

object EducationValidators {
    fun validateMentorshipRequest(message: String, area: MentorshipArea?): ValidationResult {
        return MentorshipRequestValidator.validate(
            mentorId = "dummy_mentor_id",
            menteeId = "dummy_mentee_id",
            topicArea = area,
            message = message
        )
    }

    fun validateTrainingEnrollment(training: Training, isAlreadyEnrolled: Boolean): ValidationResult {
        return TrainingEnrollmentValidator.validateEnrollment(training, isAlreadyEnrolled)
    }

    fun validateTrainingRegistration(
        title: String,
        description: String,
        format: TrainingFormat,
        seatsTotal: Int,
        price: Double,
        governorateId: String?,
        latitude: Double?,
        longitude: Double?
    ): ValidationResult {
        return TrainingRegistrationValidator.validate(
            title = title,
            description = description,
            format = format,
            seatsTotal = seatsTotal,
            price = price,
            governorateId = governorateId,
            latitude = latitude,
            longitude = longitude
        )
    }
}

object TrainingRegistrationValidator {
    fun validate(
        title: String,
        description: String,
        format: TrainingFormat,
        seatsTotal: Int,
        price: Double,
        governorateId: String?,
        latitude: Double?,
        longitude: Double?
    ): ValidationResult {
        if (title.trim().isBlank()) {
            return ValidationResult.error("Training title is required")
        }
        if (description.trim().isBlank()) {
            return ValidationResult.error("Training description is required")
        }
        if (seatsTotal <= 0) {
            return ValidationResult.error("Available seats must be greater than zero")
        }
        if (price < 0.0) {
            return ValidationResult.error("Price cannot be negative")
        }
        if (format == TrainingFormat.IN_PERSON || format == TrainingFormat.HYBRID) {
            if (governorateId.isNullOrBlank()) {
                return ValidationResult.error("Please select a governorate for in-person / hybrid venue")
            }
            if (latitude != null && longitude != null) {
                if (!GeoUtils.isValidEgyptianCoordinate(latitude, longitude)) {
                    return ValidationResult.error("Location coordinates must be within Egyptian borders")
                }
            }
        }
        return ValidationResult.success()
    }
}

object TrainingEnrollmentValidator {
    fun validateEnrollment(training: Training, isAlreadyEnrolled: Boolean): ValidationResult {
        return when {
            isAlreadyEnrolled -> ValidationResult.error("You are already enrolled in this workshop")
            training.seatsLeft <= 0 -> ValidationResult.error("This training is currently fully booked")
            training.status == com.example.models.TrainingStatus.CANCELLED -> ValidationResult.error("This training session has been cancelled")
            else -> ValidationResult.success()
        }
    }
}

object MentorshipRequestValidator {
    fun validate(
        mentorId: String,
        menteeId: String,
        topicArea: MentorshipArea?,
        message: String
    ): ValidationResult {
        val trimmedMsg = message.trim()
        return when {
            mentorId.isBlank() -> ValidationResult.error("Mentor identifier is required")
            mentorId == menteeId -> ValidationResult.error("You cannot request mentorship from yourself")
            topicArea == null -> ValidationResult.error("Please select a clinical focus area")
            trimmedMsg.isEmpty() -> ValidationResult.error("Please describe your clinical mentorship learning goals")
            trimmedMsg.length < 10 -> ValidationResult.error("Please provide at least 10 characters describing your case review or learning objectives")
            else -> ValidationResult.success()
        }
    }

    fun validateTransition(currentStatus: MentorshipRequestStatus, newStatus: MentorshipRequestStatus): ValidationResult {
        val allowed = when (currentStatus) {
            MentorshipRequestStatus.PENDING -> newStatus in listOf(
                MentorshipRequestStatus.ACCEPTED,
                MentorshipRequestStatus.REJECTED,
                MentorshipRequestStatus.CANCELLED,
                MentorshipRequestStatus.ACTIVE
            )
            MentorshipRequestStatus.ACCEPTED, MentorshipRequestStatus.ACTIVE -> newStatus in listOf(
                MentorshipRequestStatus.COMPLETED,
                MentorshipRequestStatus.CANCELLED
            )
            MentorshipRequestStatus.REJECTED,
            MentorshipRequestStatus.COMPLETED,
            MentorshipRequestStatus.CANCELLED -> false
        }
        return if (allowed) {
            ValidationResult.success()
        } else {
            ValidationResult.error("Cannot transition mentorship request from ${currentStatus.name} to ${newStatus.name}")
        }
    }
}

object ClinicalLearningCaseValidator {
    fun validateAnswerSelection(selectedOptionId: String?): ValidationResult {
        return if (selectedOptionId.isNullOrBlank()) {
            ValidationResult.error("Please select a clinical answer before submitting")
        } else {
            ValidationResult.success()
        }
    }
}

object KnowledgeSearchValidator {
    fun sanitizeQuery(query: String): String {
        return query.trim().lowercase()
    }
}

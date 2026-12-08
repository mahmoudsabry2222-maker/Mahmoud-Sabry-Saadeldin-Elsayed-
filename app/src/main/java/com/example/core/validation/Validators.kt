package com.example.core.validation

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
) {
    companion object {
        fun success(): ValidationResult = ValidationResult(isValid = true, errorMessage = null)
        fun error(message: String): ValidationResult = ValidationResult(isValid = false, errorMessage = message)
    }
}

object EmailValidator {
    private val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()

    fun validate(email: String): ValidationResult {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.error("Email address is required")
            !trimmed.matches(emailRegex) -> ValidationResult.error("Please enter a valid email address (e.g. doctor@veto.app)")
            else -> ValidationResult.success()
        }
    }
}

object PasswordValidator {
    fun validate(password: String): ValidationResult {
        return when {
            password.isEmpty() -> ValidationResult.error("Password is required")
            password.length < 6 -> ValidationResult.error("Password must be at least 6 characters")
            else -> ValidationResult.success()
        }
    }
}

object ConfirmPasswordValidator {
    fun validate(password: String, confirm: String): ValidationResult {
        return when {
            confirm.isEmpty() -> ValidationResult.error("Please confirm your password")
            password != confirm -> ValidationResult.error("Passwords do not match")
            else -> ValidationResult.success()
        }
    }
}

object RequiredValidator {
    fun validate(value: String, fieldName: String = "Field"): ValidationResult {
        val trimmed = value.trim()
        return if (trimmed.isEmpty()) {
            ValidationResult.error("$fieldName is required")
        } else {
            ValidationResult.success()
        }
    }
}

object PhoneValidator {
    fun validate(phone: String): ValidationResult {
        val trimmed = phone.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.error("Phone number is required")
            trimmed.length < 7 -> ValidationResult.error("Please enter a valid phone number")
            else -> ValidationResult.success()
        }
    }
}

object PriceValidator {
    fun validate(priceStr: String): ValidationResult {
        val trimmed = priceStr.trim()
        if (trimmed.isEmpty()) return ValidationResult.error("Price is required")
        val parsed = trimmed.toDoubleOrNull()
        return when {
            parsed == null -> ValidationResult.error("Please enter a valid numerical price")
            parsed < 0 -> ValidationResult.error("Price cannot be negative")
            else -> ValidationResult.success()
        }
    }
}

object WeightValidator {
    fun validate(weightStr: String): ValidationResult {
        val trimmed = weightStr.trim()
        if (trimmed.isEmpty()) return ValidationResult.error("Weight is required")
        val parsed = trimmed.toDoubleOrNull()
        return when {
            parsed == null -> ValidationResult.error("Please enter a valid weight in kg")
            parsed <= 0 -> ValidationResult.error("Weight must be greater than zero")
            parsed > 5000 -> ValidationResult.error("Please verify weight value")
            else -> ValidationResult.success()
        }
    }
}

object PostValidator {
    const val MAX_CONTENT_LENGTH = 5000

    fun validate(content: String, title: String? = null): ValidationResult {
        val trimmedContent = content.trim()
        val trimmedTitle = title?.trim()

        return when {
            trimmedTitle != null && trimmedTitle.isEmpty() -> {
                ValidationResult.error("Post title is required")
            }
            trimmedContent.isEmpty() -> {
                ValidationResult.error("Post content cannot be empty")
            }
            trimmedContent.length > MAX_CONTENT_LENGTH -> {
                ValidationResult.error("Post exceeds maximum allowed length of $MAX_CONTENT_LENGTH characters")
            }
            else -> ValidationResult.success()
        }
    }
}

object EmergencyCaseValidator {
    fun validateRequired(
        species: com.example.models.Species?,
        priority: com.example.models.EmergencyPriority?,
        chiefEmergency: String,
        briefHistory: String,
        helpRequested: String
    ): ValidationResult {
        if (species == null) return ValidationResult.error("Patient species is required")
        if (priority == null) return ValidationResult.error("Emergency priority is required")
        if (chiefEmergency.trim().isEmpty()) return ValidationResult.error("Chief Emergency headline is required")
        if (briefHistory.trim().isEmpty()) return ValidationResult.error("Brief clinical history is required")
        if (helpRequested.trim().isEmpty()) return ValidationResult.error("Help / Consultation requested is required")
        return ValidationResult.success()
    }
}

object EmergencyResponseValidator {
    fun validate(content: String): ValidationResult {
        val trimmed = content.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.error("Clinical response cannot be empty")
            trimmed.length < 5 -> ValidationResult.error("Response is too brief for clinical assessment")
            else -> ValidationResult.success()
        }
    }
}

object HashtagNormalizer {
    private val invalidCharsRegex = "[^A-Za-z0-9_]".toRegex()

    fun normalize(input: String): List<String> {
        return input.split(Regex("[\\s,;]+"))
            .map { token ->
                val cleaned = token.replace("#", "").replace(invalidCharsRegex, "").trim()
                if (cleaned.isNotBlank()) {
                    cleaned.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                } else ""
            }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun formatDisplay(tags: List<String>): String {
        return tags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" }
    }
}




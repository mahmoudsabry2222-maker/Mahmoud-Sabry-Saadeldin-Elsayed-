package com.example.models

data class Reference(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val authors: String = "Veterinary Evidence Panel",
    val journalOrBook: String = "Journal of Veterinary Emergency and Critical Care",
    val publicationYear: Int = 2024,
    val doi: String? = null,
    val url: String? = null,
    val source: String = journalOrBook,
    val year: Int = publicationYear
)

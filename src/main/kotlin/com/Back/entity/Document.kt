package com.Back.entity

import jakarta.persistence.*

@Entity
@Table(name = "documents")
class Document(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(columnDefinition = "TEXT")
    val title: String,

    @Column(columnDefinition = "TEXT")
    val content: String,

    @Column
    val category: String? = null
) {
    constructor() : this(null, "", "", null)
}

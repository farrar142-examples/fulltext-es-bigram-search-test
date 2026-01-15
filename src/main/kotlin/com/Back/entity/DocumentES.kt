package com.Back.entity

import org.springframework.data.annotation.Id
import org.springframework.data.elasticsearch.annotations.Document
import org.springframework.data.elasticsearch.annotations.Field
import org.springframework.data.elasticsearch.annotations.FieldType

@Document(indexName = "documents", createIndex = false)
class DocumentES(
    @Id
    val id: String? = null,

    @Field(type = FieldType.Text, analyzer = "bigram_analyzer", searchAnalyzer = "bigram_analyzer")
    val title: String,

    @Field(type = FieldType.Text, analyzer = "bigram_analyzer", searchAnalyzer = "bigram_analyzer")
    val content: String,

    @Field(type = FieldType.Keyword)
    val category: String? = null
) {
    constructor() : this(null, "", "", null)
}

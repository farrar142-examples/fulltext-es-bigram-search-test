package com.Back.repository

import com.Back.entity.Document
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface DocumentRepository : JpaRepository<Document, Long> {

    /**
     * 자연어 모드 (Natural Language Mode) - 기본 Full-Text Search
     * 단어의 관련성 점수를 기반으로 검색
     */
    @Query(
        value = "SELECT * FROM documents WHERE MATCH(title, content) AGAINST(:keyword IN NATURAL LANGUAGE MODE)",
        nativeQuery = true
    )
    fun searchNaturalLanguage(@Param("keyword") keyword: String): List<Document>

    /**
     * Boolean 모드 - 연산자를 사용한 검색
     * +: 반드시 포함, -: 제외, *: 와일드카드
     */
    @Query(
        value = "SELECT * FROM documents WHERE MATCH(title, content) AGAINST(:keyword IN BOOLEAN MODE)",
        nativeQuery = true
    )
    fun searchBooleanMode(@Param("keyword") keyword: String): List<Document>

    /**
     * 쿼리 확장 모드 - 관련 단어까지 검색 확장
     */
    @Query(
        value = "SELECT * FROM documents WHERE MATCH(title, content) AGAINST(:keyword WITH QUERY EXPANSION)",
        nativeQuery = true
    )
    fun searchWithQueryExpansion(@Param("keyword") keyword: String): List<Document>

    /**
     * N-gram 기반 Full-Text Search (한글 등 CJK 문자용)
     * ngram parser 사용
     */
    @Query(
        value = "SELECT * FROM documents WHERE MATCH(title, content) AGAINST(:keyword IN BOOLEAN MODE)",
        nativeQuery = true
    )
    fun searchNgram(@Param("keyword") keyword: String): List<Document>

    /**
     * 제목만 검색
     */
    @Query(
        value = "SELECT * FROM documents WHERE MATCH(title) AGAINST(:keyword IN BOOLEAN MODE)",
        nativeQuery = true
    )
    fun searchTitleOnly(@Param("keyword") keyword: String): List<Document>

    /**
     * 내용만 검색
     */
    @Query(
        value = "SELECT * FROM documents WHERE MATCH(content) AGAINST(:keyword IN BOOLEAN MODE)",
        nativeQuery = true
    )
    fun searchContentOnly(@Param("keyword") keyword: String): List<Document>

    /**
     * 관련성 점수 포함 검색
     */
    @Query(
        value = """
            SELECT d.*, MATCH(title, content) AGAINST(:keyword IN NATURAL LANGUAGE MODE) as score 
            FROM documents d 
            WHERE MATCH(title, content) AGAINST(:keyword IN NATURAL LANGUAGE MODE) 
            ORDER BY score DESC
        """,
        nativeQuery = true
    )
    fun searchWithScore(@Param("keyword") keyword: String): List<Document>
}

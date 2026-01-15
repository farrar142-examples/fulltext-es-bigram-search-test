package com.Back.repository

import com.Back.entity.DocumentES
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository
import org.springframework.stereotype.Repository

@Repository
interface DocumentESRepository : ElasticsearchRepository<DocumentES, String> {
    
    /**
     * match 쿼리로 title 검색 - Bi-Gram 분석기 사용
     */
    fun findByTitle(title: String): List<DocumentES>
    
    /**
     * match 쿼리로 content 검색 - Bi-Gram 분석기 사용
     */
    fun findByContent(content: String): List<DocumentES>
    
    /**
     * title 또는 content에서 검색
     */
    fun findByTitleOrContent(title: String, content: String): List<DocumentES>
    
    /**
     * title과 content 모두에서 검색 (AND 조건)
     */
    fun findByTitleAndContent(title: String, content: String): List<DocumentES>
    
    /**
     * 카테고리 필터와 함께 검색
     */
    fun findByTitleAndCategory(title: String, category: String): List<DocumentES>
    
    /**
     * 카테고리로만 검색 (terms 쿼리 - keyword 필드)
     */
    fun findByCategory(category: String): List<DocumentES>
    
    /**
     * title containing - 부분 문자열 검색
     */
    fun findByTitleContaining(title: String): List<DocumentES>
    
    /**
     * content containing - 부분 문자열 검색
     */
    fun findByContentContaining(content: String): List<DocumentES>
}

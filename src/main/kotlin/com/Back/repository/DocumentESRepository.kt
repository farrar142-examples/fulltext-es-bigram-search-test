package com.Back.repository

import com.Back.entity.DocumentES
import org.springframework.data.elasticsearch.annotations.Query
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
    
    /**
     * simple_query_string을 사용한 검색 연산자 지원
     * 지원 연산자: + (AND), | (OR), - (NOT), "" (구문), * (와일드카드), () (그룹), ~N (fuzzy/slop)
     */
    @Query("""
        {
            "simple_query_string": {
                "query": "?0",
                "fields": ["title", "content"],
                "default_operator": "AND"
            }
        }
    """)
    fun searchSimpleQueryString(query: String): List<DocumentES>
    
    /**
     * simple_query_string - OR 기본 연산자
     */
    @Query("""
        {
            "simple_query_string": {
                "query": "?0",
                "fields": ["title", "content"],
                "default_operator": "OR"
            }
        }
    """)
    fun searchSimpleQueryStringOr(query: String): List<DocumentES>
    
    /**
     * multi_match 쿼리 - 여러 필드에서 검색
     */
    @Query("""
        {
            "multi_match": {
                "query": "?0",
                "fields": ["title", "content"],
                "type": "best_fields"
            }
        }
    """)
    fun searchMultiMatch(query: String): List<DocumentES>
    
    /**
     * bool 쿼리 - must_not 사용 (제외 검색)
     */
    @Query("""
        {
            "bool": {
                "must": {
                    "multi_match": {
                        "query": "?0",
                        "fields": ["title", "content"]
                    }
                },
                "must_not": {
                    "multi_match": {
                        "query": "?1",
                        "fields": ["title", "content"]
                    }
                }
            }
        }
    """)
    fun searchWithExclusion(includeQuery: String, excludeQuery: String): List<DocumentES>
    
    /**
     * phrase 검색 (구문 검색)
     */
    @Query("""
        {
            "multi_match": {
                "query": "?0",
                "fields": ["title", "content"],
                "type": "phrase"
            }
        }
    """)
    fun searchPhrase(phrase: String): List<DocumentES>
}

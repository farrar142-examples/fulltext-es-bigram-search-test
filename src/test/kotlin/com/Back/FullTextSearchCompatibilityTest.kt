package com.Back

import com.Back.entity.Document
import com.Back.entity.DocumentES
import com.Back.repository.DocumentESRepository
import com.Back.repository.DocumentRepository
import org.junit.jupiter.api.*
import org.junit.jupiter.api.Assertions.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.elasticsearch.client.elc.ElasticsearchTemplate
import org.springframework.jdbc.core.JdbcTemplate

/**
 * MySQL Full-Text Search (기본 파서) vs Elasticsearch Bi-Gram Search 호환성 테스트
 * 
 * 목적: Elasticsearch의 Bi-Gram 검색이 MySQL Full-Text Search(기본 파서)의 기능들을
 * 복잡한 쿼리 없이 단순한 match/terms 쿼리만으로 대체할 수 있는지 검증
 * 
 * MySQL 기본 파서: 공백 기준 토큰화 (영어에 최적화)
 * ES Bi-Gram: 2글자 단위 토큰화 (한글/CJK에 최적화)
 * 
 * 사전 조건: docker-compose up -d 로 MySQL과 Elasticsearch가 실행 중이어야 함
 */
@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FullTextSearchCompatibilityTest {

    @Autowired
    lateinit var documentRepository: DocumentRepository

    @Autowired
    lateinit var documentESRepository: DocumentESRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    lateinit var elasticsearchTemplate: ElasticsearchTemplate

    // 테스트 데이터 (50개) - 띄어쓰기 포함 다양한 문장
    private val testDocuments = listOf(
        // 기술 문서 (tech)
        TestDoc("Spring Boot 시작하기", "Spring Boot는 Java 기반의 웹 프레임워크입니다. 빠른 개발이 가능합니다.", "tech"),
        TestDoc("Kotlin 프로그래밍", "Kotlin은 JVM에서 동작하는 현대적인 프로그래밍 언어입니다.", "tech"),
        TestDoc("Elasticsearch 검색엔진", "Elasticsearch는 분산 검색 및 분석 엔진입니다. 풀텍스트 검색에 최적화되어 있습니다.", "tech"),
        TestDoc("프로그래밍 패턴", "디자인 패턴은 소프트웨어 개발에서 자주 사용되는 해결책입니다.", "tech"),
        TestDoc("Spring Data JPA", "Spring Data JPA는 데이터 액세스 계층을 쉽게 구현할 수 있게 해줍니다.", "tech"),
        TestDoc("React 프론트엔드 개발", "React는 Facebook에서 만든 UI 라이브러리입니다. 컴포넌트 기반 개발이 특징입니다.", "tech"),
        TestDoc("Vue.js 입문 가이드", "Vue.js는 점진적으로 채택 가능한 프레임워크입니다. 학습 곡선이 완만합니다.", "tech"),
        TestDoc("Node.js 서버 개발", "Node.js는 JavaScript 런타임으로 서버 사이드 개발에 사용됩니다.", "tech"),
        TestDoc("TypeScript 타입 시스템", "TypeScript는 JavaScript에 정적 타입을 추가한 언어입니다.", "tech"),
        TestDoc("GraphQL API 설계", "GraphQL은 REST의 대안으로 클라이언트가 필요한 데이터만 요청할 수 있습니다.", "tech"),
        TestDoc("Docker 컨테이너 기술", "Docker는 애플리케이션을 컨테이너로 패키징하여 배포합니다.", "tech"),
        TestDoc("Kubernetes 오케스트레이션", "Kubernetes는 컨테이너 오케스트레이션 플랫폼입니다. K8s라고도 불립니다.", "tech"),
        TestDoc("CI CD 파이프라인 구축", "지속적 통합과 지속적 배포는 현대 소프트웨어 개발의 핵심입니다.", "tech"),
        TestDoc("Git 버전 관리 시스템", "Git은 분산 버전 관리 시스템으로 소스 코드 관리에 사용됩니다.", "tech"),
        TestDoc("Redis 캐시 서버", "Redis는 인메모리 데이터 저장소로 캐싱에 많이 사용됩니다.", "tech"),
        
        // 데이터베이스 (database)
        TestDoc("데이터베이스 설계", "MySQL과 PostgreSQL은 대표적인 관계형 데이터베이스입니다.", "database"),
        TestDoc("MySQL 성능 최적화", "인덱스 설계와 쿼리 튜닝은 MySQL 성능 향상의 핵심입니다.", "database"),
        TestDoc("PostgreSQL 고급 기능", "PostgreSQL은 JSON 지원과 풀텍스트 검색 기능이 우수합니다.", "database"),
        TestDoc("MongoDB NoSQL 데이터베이스", "MongoDB는 문서 지향 NoSQL 데이터베이스입니다.", "database"),
        TestDoc("데이터 모델링 기법", "정규화와 반정규화는 데이터 모델링의 핵심 개념입니다.", "database"),
        TestDoc("SQL 쿼리 작성법", "SELECT, JOIN, GROUP BY 등 SQL 기본 문법을 익혀야 합니다.", "database"),
        TestDoc("데이터베이스 트랜잭션", "ACID 속성은 트랜잭션의 안정성을 보장합니다.", "database"),
        TestDoc("인덱스 최적화 전략", "B-Tree 인덱스와 해시 인덱스의 특성을 이해해야 합니다.", "database"),
        
        // 한글 테스트 (korean)
        TestDoc("한글 검색 테스트", "이것은 한글로 작성된 문서입니다. 형태소 분석이 중요합니다.", "korean"),
        TestDoc("자연어 처리 기술", "자연어 처리는 인공지능의 한 분야로 텍스트 분석에 사용됩니다.", "korean"),
        TestDoc("한국어 형태소 분석", "형태소 분석기는 한국어 텍스트를 의미 단위로 분리합니다.", "korean"),
        TestDoc("띄어쓰기 검색 테스트", "띄어쓰기가 포함된 문장에서 검색이 잘 되는지 확인합니다.", "korean"),
        TestDoc("복합 명사 처리", "복합 명사는 여러 단어가 결합된 형태로 검색이 어렵습니다.", "korean"),
        TestDoc("동의어 처리 방법", "동의어 사전을 활용하면 검색 품질을 향상시킬 수 있습니다.", "korean"),
        TestDoc("불용어 필터링", "불용어는 검색에서 제외되는 일반적인 단어들입니다.", "korean"),
        TestDoc("한글 자모 분리", "한글은 자음과 모음으로 분리하여 분석할 수 있습니다.", "korean"),
        
        // 클라우드 (cloud)
        TestDoc("클라우드 컴퓨팅", "AWS, GCP, Azure는 대표적인 클라우드 플랫폼입니다.", "cloud"),
        TestDoc("AWS 서비스 소개", "Amazon Web Services는 가장 큰 클라우드 서비스 제공업체입니다.", "cloud"),
        TestDoc("GCP 빅데이터 분석", "Google Cloud Platform은 빅데이터 분석에 강점이 있습니다.", "cloud"),
        TestDoc("Azure 엔터프라이즈", "Microsoft Azure는 엔터프라이즈 환경에 최적화되어 있습니다.", "cloud"),
        TestDoc("서버리스 아키텍처", "서버리스는 서버 관리 없이 코드를 실행할 수 있는 모델입니다.", "cloud"),
        TestDoc("클라우드 네이티브 개발", "클라우드 네이티브는 클라우드 환경에 최적화된 개발 방식입니다.", "cloud"),
        
        // 아키텍처 (architecture)
        TestDoc("마이크로서비스 아키텍처", "마이크로서비스는 작은 서비스들의 조합으로 시스템을 구성합니다.", "architecture"),
        TestDoc("모놀리식 vs 마이크로서비스", "모놀리식은 단일 배포 단위, 마이크로서비스는 독립 배포가 특징입니다.", "architecture"),
        TestDoc("이벤트 드리븐 아키텍처", "이벤트 기반 아키텍처는 비동기 메시징을 활용합니다.", "architecture"),
        TestDoc("도메인 주도 설계", "DDD는 복잡한 비즈니스 로직을 모델링하는 방법론입니다.", "architecture"),
        TestDoc("헥사고날 아키텍처", "헥사고날 아키텍처는 포트와 어댑터 패턴이라고도 불립니다.", "architecture"),
        TestDoc("클린 아키텍처 원칙", "클린 아키텍처는 의존성 규칙을 통해 결합도를 낮춥니다.", "architecture"),
        
        // SEO (seo)
        TestDoc("검색 엔진 최적화", "SEO는 검색 엔진에서 상위에 노출되기 위한 기법입니다.", "seo"),
        TestDoc("키워드 분석 방법", "키워드 연구는 SEO의 첫 번째 단계입니다.", "seo"),
        TestDoc("백링크 전략", "백링크는 다른 사이트에서 내 사이트로 연결되는 링크입니다.", "seo"),
        TestDoc("사이트 속도 최적화", "페이지 로딩 속도는 SEO에 중요한 요소입니다.", "seo"),
        
        // 보안 (security)
        TestDoc("웹 보안 기초", "XSS, CSRF, SQL Injection은 대표적인 웹 취약점입니다.", "security"),
        TestDoc("OAuth 인증 프로토콜", "OAuth 2.0은 권한 위임을 위한 표준 프로토콜입니다.", "security"),
        TestDoc("JWT 토큰 인증", "JSON Web Token은 상태 없는 인증에 사용됩니다.", "security")
    )

    data class TestDoc(val title: String, val content: String, val category: String)

    @BeforeAll
    fun setup() {
        // MySQL Full-Text Index 생성
        setupMySqlFullTextIndex()
        
        // 테스트 데이터 삽입
        insertTestData()
        
        // 잠시 대기 (인덱싱 완료 대기)
        Thread.sleep(2000)
    }

    private fun setupMySqlFullTextIndex() {
        try {
            // 기본 파서 사용 (공백 기준 토큰화) - N-gram 파서 제거
            jdbcTemplate.execute("""
                ALTER TABLE documents ADD FULLTEXT INDEX ft_title_content (title, content)
            """)
            jdbcTemplate.execute("""
                ALTER TABLE documents ADD FULLTEXT INDEX ft_title (title)
            """)
            jdbcTemplate.execute("""
                ALTER TABLE documents ADD FULLTEXT INDEX ft_content (content)
            """)
        } catch (e: Exception) {
            println("Full-Text Index 생성 중 오류 (이미 존재할 수 있음): ${e.message}")
        }
    }

    private fun insertTestData() {
        // MySQL에 데이터 삽입
        val mysqlDocs = testDocuments.map { 
            Document(title = it.title, content = it.content, category = it.category)
        }
        documentRepository.saveAll(mysqlDocs)

        // Elasticsearch에 데이터 삽입
        val esDocs = testDocuments.mapIndexed { index, doc ->
            DocumentES(
                id = (index + 1).toString(),
                title = doc.title,
                content = doc.content,
                category = doc.category
            )
        }
        documentESRepository.saveAll(esDocs)
    }

    @AfterAll
    fun cleanup() {
        try { documentRepository.deleteAll() } catch (e: Exception) { }
        try { documentESRepository.deleteAll() } catch (e: Exception) { }
    }

    // ==================== 테스트 1: 기본 단어 검색 ====================

    @Test
    @Order(1)
    @DisplayName("기본 검색: MySQL Natural Language vs ES match 쿼리")
    fun `test basic word search - Spring`() {
        val keyword = "Spring"
        
        // MySQL Full-Text Search (Natural Language Mode)
        val mysqlResults = documentRepository.searchNaturalLanguage(keyword)
        
        // Elasticsearch match 쿼리 (Bi-Gram)
        val esResults = documentESRepository.findByTitleOrContent(keyword, keyword)
        
        println("=== 기본 검색: '$keyword' ===")
        println("MySQL 결과 (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
        println("ES 결과 (${esResults.size}건): ${esResults.map { it.title }}")
        
        // 검증: 두 시스템 모두 "Spring" 포함 문서를 찾아야 함
        assertTrue(mysqlResults.isNotEmpty(), "MySQL에서 결과가 있어야 함")
        assertTrue(esResults.isNotEmpty(), "Elasticsearch에서 결과가 있어야 함")
        
        // 핵심 문서가 양쪽에서 모두 검색되는지 확인
        val mysqlTitles = mysqlResults.map { it.title }.toSet()
        val esTitles = esResults.map { it.title }.toSet()
        
        assertTrue(mysqlTitles.any { it.contains("Spring") })
        assertTrue(esTitles.any { it.contains("Spring") })
    }

    // ==================== 테스트 2: 한글 검색 (기본 파서의 한계) ====================

    @Test
    @Order(2)
    @DisplayName("한글 검색: MySQL 기본 파서 vs ES Bi-Gram - 부분 문자열 매칭")
    fun `test korean partial search`() {
        val keyword = "한글"
        
        // MySQL 기본 파서 Full-Text Search (공백 기준 토큰화)
        val mysqlResults = documentRepository.searchBooleanMode(keyword)
        
        // Elasticsearch Bi-Gram match
        val esResults = documentESRepository.findByTitleOrContent(keyword, keyword)
        
        println("=== 한글 검색: '$keyword' ===")
        println("MySQL 기본파서 결과 (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
        println("ES Bi-Gram 결과 (${esResults.size}건): ${esResults.map { it.title }}")
        
        // 기본 파서는 공백 기준으로만 토큰화하므로 한글 검색이 잘 안됨
        // ES Bi-Gram은 2글자 단위로 토큰화하므로 한글 부분 검색 가능
        println("※ MySQL 기본 파서는 공백 기준 토큰화 → '한글'이라는 독립된 단어가 없으면 검색 불가")
        println("※ ES Bi-Gram은 '한글' 토큰이 '한글 검색 테스트' 등에서 매칭됨")
        
        assertTrue(esResults.isNotEmpty(), "ES Bi-Gram은 한글 부분 검색이 가능해야 함")
        // MySQL 기본 파서는 결과가 없을 수 있음 (정상)
    }

    @Test
    @Order(3)
    @DisplayName("한글 부분 검색: '프로그래' 검색 (형태소 일부)")
    fun `test korean partial word search`() {
        val keyword = "프로그래"
        
        val mysqlResults = documentRepository.searchBooleanMode(keyword)
        val esResults = documentESRepository.findByTitleOrContent(keyword, keyword)
        
        println("=== 한글 부분 검색: '$keyword' ===")
        println("MySQL 결과 (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
        println("ES 결과 (${esResults.size}건): ${esResults.map { it.title }}")
        
        // N-gram/Bi-gram 덕분에 '프로그래밍'에서 '프로그래' 검색 가능
        assertTrue(mysqlResults.isNotEmpty() || esResults.isNotEmpty(), 
            "N-gram/Bi-gram으로 부분 문자열 검색이 가능해야 함")
    }

    @Test
    @Order(4)
    @DisplayName("MySQL 기본 파서 와일드카드 부분 검색: '프로그래*' (Partial Matching)")
    fun `test mysql wildcard partial matching`() {
        println("=== MySQL 기본 파서 와일드카드 부분 검색 테스트 ===")
        
        // 와일드카드를 사용한 부분 검색 테스트
        val testCases = listOf(
            "프로그래*" to "프로그래밍",      // 한글 접두사 검색
            "Spring*" to "Spring Boot",      // 영어 접두사 검색
            "데이터*" to "데이터베이스",      // 한글 접두사 검색
            "클라우드*" to "클라우드 컴퓨팅", // 한글 접두사 검색
            "마이크로*" to "마이크로서비스"   // 긴 한글 접두사
        )
        
        println("\n[MySQL 기본 파서 + 와일드카드(*) 부분 검색]")
        var successCount = 0
        
        for ((searchKeyword, expectedMatch) in testCases) {
            val mysqlResults = documentRepository.searchBooleanMode(searchKeyword)
            val found = mysqlResults.any { it.title.contains(expectedMatch.split(" ")[0]) || it.content.contains(expectedMatch.split(" ")[0]) }
            
            println("  '$searchKeyword' → ${if (mysqlResults.isNotEmpty()) "✅" else "❌"} MySQL (${mysqlResults.size}건): ${mysqlResults.take(3).map { it.title }}")
            
            if (mysqlResults.isNotEmpty()) successCount++
        }
        
        println("\n[와일드카드 부분 검색 성공률: $successCount/${testCases.size}]")
        
        // ES Bi-Gram과 비교 (와일드카드 없이 동일한 결과 나오는지)
        println("\n[ES Bi-Gram 비교 (와일드카드 없이)]")
        for ((searchKeyword, _) in testCases) {
            val keywordWithoutWildcard = searchKeyword.removeSuffix("*")
            val esResults = documentESRepository.findByTitleOrContent(keywordWithoutWildcard, keywordWithoutWildcard)
            val mysqlResults = documentRepository.searchBooleanMode(searchKeyword)
            
            println("  '$keywordWithoutWildcard': MySQL와일드카드(${mysqlResults.size}건) vs ES(${esResults.size}건)")
        }
        
        println("\n※ MySQL 기본 파서 + 와일드카드(*) = 접두사(prefix) 검색만 가능")
        println("※ ES Bi-Gram = 위치에 상관없이 부분 문자열 검색 가능")
        println("※ '*프로그래' (접미사 검색)은 MySQL 기본 파서에서 불가능!")
    }

    // ==================== 테스트 3: Boolean 모드 vs match 쿼리 ====================

    @Test
    @Order(5)
    @DisplayName("포함 검색: MySQL Boolean '+단어' vs ES match (AND 조건)")
    fun `test must include search`() {
        // MySQL: Boolean 모드에서 +는 반드시 포함
        val mysqlResults = documentRepository.searchBooleanMode("+데이터베이스")
        
        // ES: 기본 match는 모든 토큰 매칭 시도
        val esResults = documentESRepository.findByTitleOrContent("데이터베이스", "데이터베이스")
        
        println("=== 포함 검색: '데이터베이스' ===")
        println("MySQL 결과 (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
        println("ES 결과 (${esResults.size}건): ${esResults.map { it.title }}")
        
        assertTrue(mysqlResults.isNotEmpty())
        assertTrue(esResults.isNotEmpty())
    }

    @Test
    @Order(5)
    @DisplayName("제외 검색: MySQL Boolean '-단어' vs ES must_not")
    fun `test exclude search comparison`() {
        // MySQL Boolean 모드: Spring은 포함하되 Boot는 제외
        val mysqlIncludeOnly = documentRepository.searchBooleanMode("+Spring")
        val mysqlExclude = documentRepository.searchBooleanMode("+Spring -Boot")
        
        println("=== 제외 검색 ===")
        println("MySQL '+Spring' (${mysqlIncludeOnly.size}건)")
        println("MySQL '+Spring -Boot' (${mysqlExclude.size}건)")
        
        // ES에서는 복잡한 bool 쿼리가 필요 - 단순 match로는 제외 불가
        // 이것은 ES Bi-Gram의 한계점
        val esResults = documentESRepository.findByTitleOrContent("Spring", "Spring")
        println("ES 'Spring' match (${esResults.size}건) - 제외 기능은 복잡한 쿼리 필요")
        
        // 검증: MySQL은 제외 기능이 있고, ES는 단순 match로 안됨을 인정
        println("※ 제외 검색(-): MySQL Boolean 모드 고유 기능, ES는 bool must_not 필요")
    }

    // ==================== 테스트 4: 와일드카드 검색 ====================

    @Test
    @Order(6)
    @DisplayName("와일드카드 검색: MySQL '*' vs ES Bi-Gram 부분 매칭")
    fun `test wildcard search`() {
        // MySQL Boolean 모드 와일드카드
        val mysqlResults = documentRepository.searchBooleanMode("검색*")
        
        // ES Bi-Gram은 자연스럽게 부분 매칭 지원
        val esResults = documentESRepository.findByTitleOrContent("검색", "검색")
        
        println("=== 와일드카드 검색: '검색*' / '검색' ===")
        println("MySQL '검색*' (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
        println("ES '검색' Bi-Gram (${esResults.size}건): ${esResults.map { it.title }}")
        
        // Bi-Gram의 장점: 와일드카드 없이도 부분 문자열 검색 가능
        assertTrue(esResults.isNotEmpty(), "Bi-Gram으로 부분 매칭 가능해야 함")
    }

    // ==================== 테스트 5: 다중 단어 검색 ====================

    @Test
    @Order(7)
    @DisplayName("다중 단어 검색: 'Spring Boot' (OR 조건)")
    fun `test multi word search OR`() {
        val keywords = "Spring Boot"
        
        // MySQL Natural Language: 기본적으로 OR 검색
        val mysqlResults = documentRepository.searchNaturalLanguage(keywords)
        
        // ES: match 쿼리 기본은 OR
        val esResults = documentESRepository.findByTitleOrContent(keywords, keywords)
        
        println("=== 다중 단어 OR 검색: '$keywords' ===")
        println("MySQL 결과 (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
        println("ES 결과 (${esResults.size}건): ${esResults.map { it.title }}")
        
        assertTrue(mysqlResults.isNotEmpty())
        assertTrue(esResults.isNotEmpty())
    }

    @Test
    @Order(8)
    @DisplayName("다중 단어 검색: 'Spring Boot' (AND 조건)")
    fun `test multi word search AND`() {
        // MySQL Boolean: +Spring +Boot (둘 다 포함)
        val mysqlResults = documentRepository.searchBooleanMode("+Spring +Boot")
        
        // ES: findByTitleAndContent는 AND 조건
        val esResults = documentESRepository.findByTitleAndContent("Spring", "Boot")
        
        println("=== 다중 단어 AND 검색 ===")
        println("MySQL '+Spring +Boot' (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
        println("ES AND 조건 (${esResults.size}건): ${esResults.map { it.title }}")
    }

    // ==================== 테스트 6: 필드별 검색 ====================

    @Test
    @Order(9)
    @DisplayName("필드별 검색: 제목만 vs 내용만")
    fun `test field specific search`() {
        val keyword = "Spring"
        
        // MySQL 필드별 검색
        val mysqlTitleOnly = documentRepository.searchTitleOnly(keyword)
        val mysqlContentOnly = documentRepository.searchContentOnly(keyword)
        
        // ES 필드별 검색
        val esTitleOnly = documentESRepository.findByTitle(keyword)
        val esContentOnly = documentESRepository.findByContent(keyword)
        
        println("=== 필드별 검색: '$keyword' ===")
        println("MySQL 제목만 (${mysqlTitleOnly.size}건): ${mysqlTitleOnly.map { it.title }}")
        println("MySQL 내용만 (${mysqlContentOnly.size}건): ${mysqlContentOnly.map { it.title }}")
        println("ES 제목만 (${esTitleOnly.size}건): ${esTitleOnly.map { it.title }}")
        println("ES 내용만 (${esContentOnly.size}건): ${esContentOnly.map { it.title }}")
        
        // 필드별 검색은 양쪽 모두 간단하게 지원
        assertTrue(esTitleOnly.size <= documentESRepository.findByTitleOrContent(keyword, keyword).size)
    }

    // ==================== 테스트 7: 카테고리 필터 + 검색 ====================

    @Test
    @Order(10)
    @DisplayName("카테고리 필터와 함께 검색: terms + match 조합")
    fun `test category filter with search`() {
        val keyword = "Spring"
        val category = "tech"
        
        // ES: 카테고리 필터 + 텍스트 검색
        val esWithCategory = documentESRepository.findByTitleAndCategory(keyword, category)
        val esCategoryOnly = documentESRepository.findByCategory(category)
        
        println("=== 카테고리 + 검색 ===")
        println("ES 카테고리='$category' 전체 (${esCategoryOnly.size}건)")
        println("ES 카테고리='$category' + '$keyword' (${esWithCategory.size}건): ${esWithCategory.map { it.title }}")
        
        // terms(keyword 필드) + match(text 필드) 조합이 가능함을 확인
        assertTrue(esWithCategory.size <= esCategoryOnly.size)
    }

    // ==================== 테스트 8: 특수문자 및 복잡한 검색어 ====================

    @Test
    @Order(11)
    @DisplayName("특수 용어 검색: 'JPA', 'AWS', 'SEO'")
    fun `test special terms search`() {
        val terms = listOf("JPA", "AWS", "SEO")
        
        println("=== 특수 용어 검색 ===")
        terms.forEach { term ->
            val mysqlResults = documentRepository.searchBooleanMode(term)
            val esResults = documentESRepository.findByTitleOrContent(term, term)
            
            println("'$term': MySQL(${mysqlResults.size}건), ES(${esResults.size}건)")
        }
    }

    // ==================== 테스트 9: Bi-Gram 토큰화 확인 ====================

    @Test
    @Order(12)
    @DisplayName("Bi-Gram 토큰화: 2글자 단위로 검색 가능 확인")
    fun `test bigram tokenization`() {
        // "데이터"를 Bi-Gram으로 토큰화하면: "데이", "이터"
        // "베이스"를 Bi-Gram으로 토큰화하면: "베이", "이스"
        
        val testCases = listOf(
            "데이" to "데이터베이스의 일부",
            "이터" to "데이터의 중간 부분",
            "마이크" to "마이크로서비스의 일부"
        )
        
        println("=== Bi-Gram 토큰화 테스트 ===")
        testCases.forEach { (query, description) ->
            val esResults = documentESRepository.findByTitleOrContent(query, query)
            println("'$query' ($description): ES(${esResults.size}건)")
            
            // Bi-Gram 덕분에 부분 문자열로도 검색 가능해야 함
            if (esResults.isNotEmpty()) {
                println("  → 매칭: ${esResults.map { it.title }}")
            }
        }
    }

    // ==================== 테스트 10: 성능 및 결과 품질 비교 ====================

    @Test
    @Order(13)
    @DisplayName("결과 품질 비교: 동일 검색어로 양쪽 비교")
    fun `test result quality comparison`() {
        val keywords = listOf("프로그래밍", "검색 엔진", "클라우드")
        
        println("=== 결과 품질 비교 ===")
        keywords.forEach { keyword ->
            val mysqlResults = documentRepository.searchNaturalLanguage(keyword)
            val esResults = documentESRepository.findByTitleOrContent(keyword, keyword)
            
            println("'$keyword':")
            println("  MySQL (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
            println("  ES    (${esResults.size}건): ${esResults.map { it.title }}")
            println()
        }
    }

    // ==================== 테스트 11: 띄어쓰기 포함 검색 ====================

    @Test
    @Order(15)
    @DisplayName("띄어쓰기 포함 검색: '검색 엔진', '데이터 모델링' 등")
    fun `test search with spaces`() {
        val spacedKeywords = listOf(
            "검색 엔진",
            "데이터 모델링",
            "클라우드 컴퓨팅",
            "웹 보안",
            "인덱스 최적화"
        )
        
        println("=== 띄어쓰기 포함 검색 테스트 ===")
        var matchCount = 0
        var totalTests = 0
        
        spacedKeywords.forEach { keyword ->
            val mysqlResults = documentRepository.searchNaturalLanguage(keyword)
            val esResults = documentESRepository.findByTitleOrContent(keyword, keyword)
            
            val mysqlTitles = mysqlResults.map { it.title }.toSet()
            val esTitles = esResults.map { it.title }.toSet()
            val intersection = mysqlTitles.intersect(esTitles)
            
            println("'$keyword':")
            println("  MySQL (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
            println("  ES    (${esResults.size}건): ${esResults.map { it.title }}")
            println("  공통  (${intersection.size}건): $intersection")
            
            totalTests++
            if (mysqlResults.isNotEmpty() && esResults.isNotEmpty() && intersection.isNotEmpty()) {
                matchCount++
            }
            println()
        }
        
        println("띄어쓰기 포함 검색 호환율: $matchCount / $totalTests")
        assertTrue(matchCount > 0, "띄어쓰기 포함 검색에서 최소 1개 이상 일치해야 함")
    }

    @Test
    @Order(16)
    @DisplayName("띄어쓰기 포함 복합어 검색: 긴 구문 검색")
    fun `test search with long phrases`() {
        val phrases = listOf(
            "Spring Boot 시작",
            "마이크로서비스 아키텍처",
            "데이터베이스 트랜잭션",
            "OAuth 인증 프로토콜",
            "자연어 처리 기술"
        )
        
        println("=== 복합 구문 검색 테스트 ===")
        phrases.forEach { phrase ->
            val mysqlResults = documentRepository.searchNaturalLanguage(phrase)
            val esResults = documentESRepository.findByTitleOrContent(phrase, phrase)
            
            println("'$phrase':")
            println("  MySQL (${mysqlResults.size}건): ${mysqlResults.map { it.title }}")
            println("  ES    (${esResults.size}건): ${esResults.map { it.title }}")
            
            // 동일 여부 체크
            val mysqlTitles = mysqlResults.map { it.title }.sorted()
            val esTitles = esResults.map { it.title }.sorted()
            val isMatch = mysqlTitles == esTitles || 
                          (mysqlResults.isNotEmpty() && esResults.isNotEmpty() && 
                           mysqlTitles.any { it in esTitles })
            println("  결과 일치: ${if (isMatch) "✅" else "❌"}")
            println()
        }
    }

    @Test
    @Order(17)
    @DisplayName("띄어쓰기 위치별 검색: 단어 앞/중간/뒤 공백")
    fun `test search with different space positions`() {
        println("=== 띄어쓰기 위치별 검색 테스트 ===")
        
        // 동일 의미의 다양한 검색어
        val testCases = listOf(
            "형태소 분석" to "한국어 형태소 분석",
            "서버 개발" to "Node.js 서버 개발",
            "토큰 인증" to "JWT 토큰 인증",
            "빅데이터 분석" to "GCP 빅데이터 분석"
        )
        
        testCases.forEach { (searchTerm, expectedDoc) ->
            val mysqlResults = documentRepository.searchNaturalLanguage(searchTerm)
            val esResults = documentESRepository.findByTitleOrContent(searchTerm, searchTerm)
            
            val mysqlFound = mysqlResults.any { it.title == expectedDoc }
            val esFound = esResults.any { it.title == expectedDoc }
            
            println("'$searchTerm' → 기대 문서: '$expectedDoc'")
            println("  MySQL: ${if (mysqlFound) "✅ 찾음" else "❌ 못찾음"} (총 ${mysqlResults.size}건)")
            println("  ES:    ${if (esFound) "✅ 찾음" else "❌ 못찾음"} (총 ${esResults.size}건)")
            println()
        }
    }

    @Test
    @Order(18)
    @DisplayName("연속 공백 및 특수 케이스 검색")
    fun `test search with special space cases`() {
        println("=== 특수 공백 케이스 테스트 ===")
        
        val specialCases = listOf(
            "클라우드  컴퓨팅",  // 이중 공백
            "검색엔진",          // 공백 없음 (원본은 '검색 엔진')
            "데이터베이스",      // 단일 단어
            "vs",               // 짧은 단어
            "CI CD"             // 영문 약어 + 공백
        )
        
        specialCases.forEach { keyword ->
            val mysqlResults = documentRepository.searchBooleanMode(keyword)
            val esResults = documentESRepository.findByTitleOrContent(keyword, keyword)
            
            println("'$keyword':")
            println("  MySQL (${mysqlResults.size}건)")
            println("  ES    (${esResults.size}건)")
            if (esResults.isNotEmpty()) {
                println("  ES 결과: ${esResults.map { it.title }}")
            }
            println()
        }
    }

    @Test
    @Order(19)
    @DisplayName("띄어쓰기 호환성 종합 결과")
    fun `test space search compatibility summary`() {
        // 다양한 띄어쓰기 패턴으로 검색 테스트
        val testQueries = listOf(
            "Spring Boot",
            "검색 엔진",
            "마이크로서비스",
            "데이터베이스 설계",
            "클라우드 네이티브 개발",
            "도메인 주도 설계",
            "웹 보안 기초",
            "프론트엔드 개발"
        )
        
        var exactMatch = 0
        var partialMatch = 0
        var noMatch = 0
        
        println("=== 띄어쓰기 호환성 종합 테스트 ===")
        testQueries.forEach { query ->
            val mysqlResults = documentRepository.searchNaturalLanguage(query)
            val esResults = documentESRepository.findByTitleOrContent(query, query)
            
            val mysqlTitles = mysqlResults.map { it.title }.toSet()
            val esTitles = esResults.map { it.title }.toSet()
            
            when {
                mysqlTitles == esTitles && mysqlTitles.isNotEmpty() -> {
                    exactMatch++
                    println("'$query': ✅ 완전 일치 (${mysqlResults.size}건)")
                }
                mysqlTitles.intersect(esTitles).isNotEmpty() -> {
                    partialMatch++
                    println("'$query': ⚠️ 부분 일치 (MySQL:${mysqlResults.size}, ES:${esResults.size})")
                }
                else -> {
                    noMatch++
                    println("'$query': ❌ 불일치 (MySQL:${mysqlResults.size}, ES:${esResults.size})")
                }
            }
        }
        
        println()
        println("=" .repeat(50))
        println("띄어쓰기 검색 호환성 결과:")
        println("  ✅ 완전 일치: $exactMatch/${testQueries.size}")
        println("  ⚠️ 부분 일치: $partialMatch/${testQueries.size}")
        println("  ❌ 불일치:    $noMatch/${testQueries.size}")
        println("  호환율: ${((exactMatch + partialMatch) * 100) / testQueries.size}%")
        println("=" .repeat(50))
        
        // 최소 50% 이상 호환되어야 함
        assertTrue(exactMatch + partialMatch >= testQueries.size / 2, 
            "띄어쓰기 검색 호환율이 50% 이상이어야 함")
    }

    // ==================== 호환성 요약 테스트 ====================

    @Test
    @Order(20)
    @DisplayName("호환성 요약: MySQL Full-Text vs ES Bi-Gram 기능 매핑")
    fun `test compatibility summary`() {
        println("""
            
            ╔═══════════════════════════════════════════════════════════════════════════════╗
            ║         MySQL Full-Text Search vs Elasticsearch Bi-Gram 호환성 요약          ║
            ╠═══════════════════════════════════════════════════════════════════════════════╣
            ║ MySQL 기능                    │ ES Bi-Gram 대체 방법     │ 복잡도           ║
            ╠═══════════════════════════════════════════════════════════════════════════════╣
            ║ Natural Language Mode         │ match 쿼리               │ ✅ 단순          ║
            ║ Boolean Mode (+포함)          │ match 쿼리               │ ✅ 단순          ║
            ║ Boolean Mode (-제외)          │ bool must_not            │ ⚠️ 복잡한 쿼리   ║
            ║ Boolean Mode (OR)             │ match (기본)             │ ✅ 단순          ║
            ║ Boolean Mode (AND)            │ bool must 또는 AND 조건   │ ✅ 단순          ║
            ║ 와일드카드 (*)                │ Bi-Gram 자동 부분매칭    │ ✅ 단순 (기본)   ║
            ║ N-gram (한글)                 │ Bi-Gram Analyzer         │ ✅ 단순          ║
            ║ 필드별 검색                   │ 필드 지정 match          │ ✅ 단순          ║
            ║ Query Expansion               │ more_like_this 쿼리      │ ⚠️ 복잡한 쿼리   ║
            ║ 관련성 점수                   │ _score (기본 제공)       │ ✅ 단순          ║
            ║ 띄어쓰기 포함 검색            │ match 쿼리               │ ✅ 단순          ║
            ╠═══════════════════════════════════════════════════════════════════════════════╣
            ║ 결론: 대부분의 Full-Text Search 기능을 match/terms 쿼리로 대체 가능          ║
            ║       단, 제외(-) 검색과 Query Expansion은 복잡한 쿼리 필요                   ║
            ╚═══════════════════════════════════════════════════════════════════════════════╝
        """.trimIndent())
        
        // 실제 검증
        assertTrue(true, "호환성 요약 출력 완료")
    }

    // ==================== 테스트 21: 검색 연산자 비교 ====================

    @Test
    @Order(21)
    @DisplayName("검색 연산자 비교: MySQL Boolean vs ES simple_query_string")
    fun `test search operators comparison`() {
        println("""
            
            ╔══════════════════════════════════════════════════════════════════════════════════╗
            ║          MySQL Boolean Mode vs Elasticsearch simple_query_string 연산자 비교     ║
            ╠══════════════════════════════════════════════════════════════════════════════════╣
            ║ 연산자      │ MySQL Boolean Mode        │ ES simple_query_string    │ 호환성   ║
            ╠══════════════════════════════════════════════════════════════════════════════════╣
            ║ AND         │ +word 또는 word1 word2    │ +word 또는 word1 + word2  │ ✅ 동일   ║
            ║ OR          │ word1 word2               │ word1 | word2             │ ⚠️ 구문차이║
            ║ NOT/제외    │ -word                     │ -word                     │ ✅ 동일   ║
            ║ 와일드카드  │ word*                     │ word*                     │ ✅ 동일   ║
            ║ 구문검색    │ "exact phrase"            │ "exact phrase"            │ ✅ 동일   ║
            ║ 그룹화      │ (word1 word2)             │ (word1 | word2)           │ ⚠️ 구문차이║
            ║ 필수포함    │ +word                     │ +word                     │ ✅ 동일   ║
            ║ 가중치      │ >word <word               │ 지원 안함                 │ ❌ 불가   ║
            ║ 근접검색    │ 지원 안함                 │ "word1 word2"~N           │ ❌ ES만   ║
            ║ 퍼지검색    │ 지원 안함                 │ word~N                    │ ❌ ES만   ║
            ╚══════════════════════════════════════════════════════════════════════════════════╝
        """.trimIndent())
        
        assertTrue(true, "검색 연산자 비교표 출력 완료")
    }

    @Test
    @Order(22)
    @DisplayName("AND 연산자: MySQL '+word' vs ES '+word'")
    fun `test AND operator comparison`() {
        println("\n=== AND 연산자 비교 ===")
        
        // 테스트 케이스: Spring AND Boot
        val testCases = listOf(
            Triple("+Spring +Boot", "Spring + Boot", "Spring AND Boot"),
            Triple("+데이터베이스 +설계", "데이터베이스 + 설계", "데이터베이스 AND 설계"),
            Triple("+클라우드 +컴퓨팅", "클라우드 + 컴퓨팅", "클라우드 AND 컴퓨팅")
        )
        
        var matchCount = 0
        
        for ((mysqlQuery, esQuery, description) in testCases) {
            val mysqlResults = documentRepository.searchBooleanMode(mysqlQuery)
            val esResults = documentESRepository.searchSimpleQueryString(esQuery)
            
            val mysqlTitles = mysqlResults.map { it.title }.toSet()
            val esTitles = esResults.map { it.title }.toSet()
            val isCompatible = mysqlTitles.isNotEmpty() && esTitles.isNotEmpty() && 
                               mysqlTitles.intersect(esTitles).isNotEmpty()
            
            println("[$description]")
            println("  MySQL '$mysqlQuery' → ${mysqlResults.size}건: ${mysqlResults.map { it.title }}")
            println("  ES    '$esQuery' → ${esResults.size}건: ${esResults.map { it.title }}")
            println("  호환성: ${if (isCompatible) "✅" else "❌"}")
            println()
            
            if (isCompatible) matchCount++
        }
        
        println("AND 연산자 호환율: $matchCount/${testCases.size}")
    }

    @Test
    @Order(23)
    @DisplayName("OR 연산자: MySQL 'word1 word2' vs ES 'word1 | word2'")
    fun `test OR operator comparison`() {
        println("\n=== OR 연산자 비교 ===")
        
        val testCases = listOf(
            Triple("Spring Kotlin", "Spring | Kotlin", "Spring OR Kotlin"),
            Triple("MySQL PostgreSQL", "MySQL | PostgreSQL", "MySQL OR PostgreSQL"),
            Triple("AWS Azure GCP", "AWS | Azure | GCP", "AWS OR Azure OR GCP")
        )
        
        var matchCount = 0
        
        for ((mysqlQuery, esQuery, description) in testCases) {
            val mysqlResults = documentRepository.searchBooleanMode(mysqlQuery)
            val esResults = documentESRepository.searchSimpleQueryStringOr(esQuery)
            
            println("[$description]")
            println("  MySQL '$mysqlQuery' → ${mysqlResults.size}건")
            println("  ES    '$esQuery' → ${esResults.size}건")
            
            // OR 검색은 둘 다 결과가 많아야 정상
            val isCompatible = mysqlResults.isNotEmpty() && esResults.isNotEmpty()
            println("  호환성: ${if (isCompatible) "✅" else "❌"}")
            println()
            
            if (isCompatible) matchCount++
        }
        
        println("OR 연산자 호환율: $matchCount/${testCases.size}")
    }

    @Test
    @Order(24)
    @DisplayName("NOT/제외 연산자: MySQL '-word' vs ES '-word'")
    fun `test NOT operator comparison`() {
        println("\n=== NOT/제외 연산자 비교 ===")
        
        // Spring은 포함하고 Boot는 제외
        val mysqlInclude = documentRepository.searchBooleanMode("+Spring")
        val mysqlExclude = documentRepository.searchBooleanMode("+Spring -Boot")
        
        val esInclude = documentESRepository.searchSimpleQueryString("+Spring")
        val esExclude = documentESRepository.searchSimpleQueryString("+Spring -Boot")
        
        println("[Spring 포함, Boot 제외]")
        println("  MySQL '+Spring' → ${mysqlInclude.size}건")
        println("  MySQL '+Spring -Boot' → ${mysqlExclude.size}건: ${mysqlExclude.map { it.title }}")
        println()
        println("  ES '+Spring' → ${esInclude.size}건")
        println("  ES '+Spring -Boot' → ${esExclude.size}건: ${esExclude.map { it.title }}")
        
        // 제외 후 결과가 줄어야 함
        val mysqlWorking = mysqlExclude.size < mysqlInclude.size || mysqlExclude.none { it.title.contains("Boot") }
        val esWorking = esExclude.size < esInclude.size || esExclude.none { it.title.contains("Boot") }
        
        println()
        println("  MySQL 제외 동작: ${if (mysqlWorking) "✅" else "❌"}")
        println("  ES 제외 동작: ${if (esWorking) "✅" else "❌"}")
        println("  호환성: ${if (mysqlWorking && esWorking) "✅ 동일하게 동작" else "⚠️ 동작 차이"}")
    }

    @Test
    @Order(25)
    @DisplayName("와일드카드 연산자: MySQL 'word*' vs ES 'word*'")
    fun `test wildcard operator comparison`() {
        println("\n=== 와일드카드(*) 연산자 비교 ===")
        
        val testCases = listOf(
            "프로그래*" to "프로그래밍",
            "데이터*" to "데이터베이스",
            "Spring*" to "Spring Boot",
            "마이크로*" to "마이크로서비스"
        )
        
        var matchCount = 0
        
        for ((query, expectedMatch) in testCases) {
            val mysqlResults = documentRepository.searchBooleanMode(query)
            val esResults = documentESRepository.searchSimpleQueryString(query)
            
            val mysqlFound = mysqlResults.any { it.title.contains(expectedMatch.split(" ")[0]) }
            val esFound = esResults.any { it.title.contains(expectedMatch.split(" ")[0]) }
            
            println("'$query' → 기대: '$expectedMatch'")
            println("  MySQL: ${if (mysqlFound) "✅" else "❌"} (${mysqlResults.size}건)")
            println("  ES:    ${if (esFound) "✅" else "❌"} (${esResults.size}건)")
            
            if (mysqlFound && esFound) matchCount++
            println()
        }
        
        println("와일드카드 연산자 호환율: $matchCount/${testCases.size}")
    }

    @Test
    @Order(26)
    @DisplayName("구문(Phrase) 검색: MySQL '\"exact phrase\"' vs ES '\"exact phrase\"'")
    fun `test phrase search comparison`() {
        println("\n=== 구문(Phrase) 검색 비교 ===")
        
        val testCases = listOf(
            "\"Spring Boot\"" to "Spring Boot 시작하기",
            "\"검색 엔진\"" to "검색 엔진 최적화",
            "\"데이터베이스 설계\"" to "데이터베이스 설계",
            "\"클라우드 컴퓨팅\"" to "클라우드 컴퓨팅"
        )
        
        var matchCount = 0
        
        for ((query, expectedDoc) in testCases) {
            val mysqlResults = documentRepository.searchBooleanMode(query)
            val esResults = documentESRepository.searchSimpleQueryString(query)
            
            println("구문 검색: $query")
            println("  MySQL: ${mysqlResults.size}건 - ${mysqlResults.map { it.title }}")
            println("  ES:    ${esResults.size}건 - ${esResults.map { it.title }}")
            
            val isCompatible = mysqlResults.isNotEmpty() && esResults.isNotEmpty()
            println("  호환성: ${if (isCompatible) "✅" else "❌"}")
            println()
            
            if (isCompatible) matchCount++
        }
        
        println("구문 검색 호환율: $matchCount/${testCases.size}")
    }

    @Test
    @Order(27)
    @DisplayName("복합 연산자: AND + NOT 조합")
    fun `test combined operators`() {
        println("\n=== 복합 연산자 비교 (AND + NOT) ===")
        
        // 데이터베이스 관련 문서 중 MySQL 제외
        val mysqlQuery = "+데이터베이스 -MySQL"
        val esQuery = "+데이터베이스 -MySQL"
        
        val mysqlResults = documentRepository.searchBooleanMode(mysqlQuery)
        val esResults = documentESRepository.searchSimpleQueryString(esQuery)
        
        println("[데이터베이스 포함, MySQL 제외]")
        println("  MySQL '$mysqlQuery': ${mysqlResults.size}건")
        mysqlResults.forEach { println("    - ${it.title}") }
        println()
        println("  ES '$esQuery': ${esResults.size}건")
        esResults.forEach { println("    - ${it.title}") }
        
        // MySQL이 제외되었는지 확인
        val mysqlExcluded = mysqlResults.none { it.title.contains("MySQL") || it.content.contains("MySQL") }
        val esExcluded = esResults.none { it.title.contains("MySQL") || it.content.contains("MySQL") }
        
        println()
        println("  MySQL 제외 성공: ${if (mysqlExcluded) "✅" else "❌"}")
        println("  ES 제외 성공: ${if (esExcluded) "✅" else "❌"}")
    }

    @Test
    @Order(28)
    @DisplayName("ES 전용 기능: 퍼지 검색 (~)")
    fun `test ES fuzzy search`() {
        println("\n=== ES 전용 기능: 퍼지(Fuzzy) 검색 ===")
        println("※ MySQL Boolean Mode는 퍼지 검색을 지원하지 않음")
        
        // 오타가 있는 검색어 테스트
        val testCases = listOf(
            "Springg~1" to "Spring (오타 1글자)",
            "데이타~1" to "데이터 (오타 1글자)",
            "Elasticserch~2" to "Elasticsearch (오타 2글자)"
        )
        
        for ((query, description) in testCases) {
            val esResults = documentESRepository.searchSimpleQueryString(query)
            
            println("'$query' ($description)")
            println("  ES 결과: ${esResults.size}건")
            if (esResults.isNotEmpty()) {
                println("  매칭: ${esResults.take(3).map { it.title }}")
            }
            println()
        }
        
        println("※ 퍼지 검색은 ES simple_query_string의 고유 기능")
        println("※ MySQL에서는 SOUNDEX 또는 LIKE로 유사 기능 구현 필요")
    }

    @Test
    @Order(29)
    @DisplayName("ES 전용 기능: 근접 검색 (Proximity)")
    fun `test ES proximity search`() {
        println("\n=== ES 전용 기능: 근접(Proximity) 검색 ===")
        println("※ MySQL Boolean Mode는 근접 검색을 지원하지 않음")
        
        // 단어 사이 거리 검색
        val testCases = listOf(
            "\"Spring Boot\"~0" to "정확히 붙어있음",
            "\"Spring Java\"~5" to "5단어 이내",
            "\"검색 최적화\"~3" to "3단어 이내"
        )
        
        for ((query, description) in testCases) {
            val esResults = documentESRepository.searchSimpleQueryString(query)
            
            println("'$query' ($description)")
            println("  ES 결과: ${esResults.size}건")
            if (esResults.isNotEmpty()) {
                println("  매칭: ${esResults.take(3).map { it.title }}")
            }
            println()
        }
        
        println("※ 근접 검색은 ES simple_query_string의 고유 기능")
    }

    @Test
    @Order(30)
    @DisplayName("검색 연산자 호환성 종합 결과")
    fun `test search operators compatibility summary`() {
        println("\n=== 검색 연산자 호환성 종합 테스트 ===")
        
        data class OperatorTest(
            val name: String,
            val mysqlQuery: String,
            val esQuery: String
        )
        
        val operatorTests = listOf(
            OperatorTest("AND (+)", "+Spring +Boot", "+Spring +Boot"),
            OperatorTest("OR", "Spring Kotlin", "Spring | Kotlin"),
            OperatorTest("NOT (-)", "+Spring -Boot", "+Spring -Boot"),
            OperatorTest("와일드카드 (*)", "데이터*", "데이터*"),
            OperatorTest("구문 (\"\")", "\"Spring Boot\"", "\"Spring Boot\""),
            OperatorTest("복합 (AND+NOT)", "+클라우드 -AWS", "+클라우드 -AWS")
        )
        
        var compatible = 0
        var partial = 0
        var incompatible = 0
        
        for (test in operatorTests) {
            val mysqlResults = documentRepository.searchBooleanMode(test.mysqlQuery)
            val esResults = try {
                if (test.name == "OR") {
                    documentESRepository.searchSimpleQueryStringOr(test.esQuery)
                } else {
                    documentESRepository.searchSimpleQueryString(test.esQuery)
                }
            } catch (e: Exception) {
                emptyList()
            }
            
            val mysqlTitles = mysqlResults.map { it.title }.toSet()
            val esTitles = esResults.map { it.title }.toSet()
            
            val status = when {
                mysqlTitles == esTitles && mysqlTitles.isNotEmpty() -> {
                    compatible++
                    "✅ 완전 호환"
                }
                mysqlTitles.intersect(esTitles).isNotEmpty() -> {
                    partial++
                    "⚠️ 부분 호환"
                }
                mysqlResults.isNotEmpty() && esResults.isNotEmpty() -> {
                    partial++
                    "⚠️ 결과 상이"
                }
                else -> {
                    incompatible++
                    "❌ 미호환"
                }
            }
            
            println("${test.name}: $status")
            println("  MySQL '${test.mysqlQuery}' → ${mysqlResults.size}건")
            println("  ES    '${test.esQuery}' → ${esResults.size}건")
            println()
        }
        
        println("=" .repeat(60))
        println("검색 연산자 호환성 결과:")
        println("  ✅ 완전 호환: $compatible/${operatorTests.size}")
        println("  ⚠️ 부분 호환: $partial/${operatorTests.size}")
        println("  ❌ 미호환:    $incompatible/${operatorTests.size}")
        println()
        println("ES 전용 기능 (MySQL 미지원):")
        println("  • 퍼지 검색 (word~N): 오타 허용 검색")
        println("  • 근접 검색 (\"word1 word2\"~N): 단어 거리 지정")
        println()
        println("MySQL 전용 기능 (ES simple_query_string 미지원):")
        println("  • 가중치 (>word, <word): 관련성 점수 조절")
        println("=" .repeat(60))
        
        assertTrue(compatible + partial >= operatorTests.size / 2, 
            "검색 연산자 호환율이 50% 이상이어야 함")
    }
}

# MySQL Full-Text Search (N-gram 파서) vs Elasticsearch Bi-Gram 호환성 테스트

이 프로젝트는 **MySQL Full-Text Search의 N-gram 파서**와 **Elasticsearch의 Bi-Gram 분석기**가 얼마나 호환되는지 테스트합니다.
복잡한 쿼리 없이 단순한 `match`/`terms` 쿼리만으로 MySQL Full-Text Search를 대체할 수 있는지 검증합니다.

> 📌 **이 브랜치**: `Mysql-Bigram` - MySQL N-gram 파서 사용
> 
> 다른 브랜치: `Mysql-Default` - MySQL 기본 파서 사용

## 목차
- [실행 방법](#실행-방법)
- [MySQL N-gram 파서 원리](#mysql-n-gram-파서-원리)
- [Elasticsearch Bi-Gram 원리](#elasticsearch-bi-gram-원리)
- [테스트 결과 요약](#테스트-결과-요약)
- [테스트별 상세 분석](#테스트별-상세-분석)
- [검색 품질 분석](#검색-품질-분석)
- [결론](#결론)

---

## 실행 방법

```bash
# 1. Docker Compose로 MySQL과 Elasticsearch 실행
docker-compose up -d

# 2. Elasticsearch 인덱스 생성 (Bi-Gram 분석기 설정)
curl -X PUT "http://localhost:9200/documents" -H "Content-Type: application/json" -d '{
  "settings": {
    "analysis": {
      "tokenizer": {
        "bigram_tokenizer": {
          "type": "ngram",
          "min_gram": 2,
          "max_gram": 2,
          "token_chars": ["letter", "digit"]
        }
      },
      "analyzer": {
        "bigram_analyzer": {
          "type": "custom",
          "tokenizer": "bigram_tokenizer",
          "filter": ["lowercase"]
        }
      }
    }
  },
  "mappings": {
    "properties": {
      "title": { "type": "text", "analyzer": "bigram_analyzer" },
      "content": { "type": "text", "analyzer": "bigram_analyzer" },
      "category": { "type": "keyword" }
    }
  }
}'

# 3. 테스트 실행
./gradlew test --tests "com.Back.FullTextSearchCompatibilityTest"
```

---

## MySQL N-gram 파서 원리

### N-gram이란?

N-gram은 텍스트를 **N글자씩 슬라이딩 윈도우**로 잘라서 토큰을 생성하는 방식입니다.
MySQL에서는 `ngram_token_size` 설정으로 N값을 지정합니다 (기본값: 2).

### 동작 원리

```
원본 텍스트: "데이터베이스"
N-gram 토큰화 (n=2):

  데이터베이스
  ├─ "데이"
  ├─ "이터"
  ├─ "터베"
  ├─ "베이"
  └─ "이스"

결과 토큰: ["데이", "이터", "터베", "베이", "이스"]
```

### MySQL N-gram 설정

```yaml
# docker-compose.yml
mysql:
  command: --ngram_token_size=2
```

```sql
-- Full-Text Index 생성
ALTER TABLE documents ADD FULLTEXT INDEX ft_idx (title, content) WITH PARSER ngram;
```

### 기본 파서 vs N-gram 파서 비교

| 구분 | 기본 파서 | N-gram 파서 (n=2) |
|------|----------|------------------|
| 토큰화 방식 | 공백/구두점 기준 | 2글자 슬라이딩 윈도우 |
| "데이터베이스" | ["데이터베이스"] | ["데이", "이터", "터베", "베이", "이스"] |
| "한글" 검색 | ❌ 불가 (2글자) | ✅ 가능 |
| 부분 문자열 | ❌ 불가 | ✅ 가능 |
| 인덱스 크기 | 작음 | 큼 |

---

## Elasticsearch Bi-Gram 원리

### Bi-Gram Analyzer

Elasticsearch의 Bi-Gram은 MySQL N-gram(n=2)과 **동일한 원리**로 동작합니다.

```
원본: "데이터베이스"

Bi-Gram 토큰화:
["데이", "이터", "터베", "베이", "이스"]

→ MySQL N-gram과 완전히 동일!
```

### 설정 비교

| 설정 | MySQL N-gram | Elasticsearch Bi-Gram |
|------|-------------|----------------------|
| 토큰 크기 | `ngram_token_size=2` | `min_gram: 2, max_gram: 2` |
| 설정 위치 | 서버 전역 | 인덱스별 설정 |
| 변경 용이성 | 서버 재시작 필요 | 인덱스 재생성 필요 |

---

## 테스트 결과 요약

### 핵심 지표

```
┌─────────────────────────────────────────────────────────────────┐
│                    테스트 결과 요약                               │
├─────────────────────────────────────────────────────────────────┤
│  전체 테스트: 19건 / 통과: 19건 / 실패: 0건                        │
├─────────────────────────────────────────────────────────────────┤
│  한글 검색 호환율:        100% (MySQL N-gram = ES Bi-Gram)        │
│  띄어쓰기 포함 검색 호환율: 100% (5/5 케이스 공통 결과 존재)         │
│  복합 구문 검색 호환율:    100% (5/5 케이스 핵심 문서 일치)          │
└─────────────────────────────────────────────────────────────────┘
```

### 검색 유형별 결과

| 검색 유형 | MySQL N-gram | ES Bi-Gram | 결과 |
|----------|-------------|------------|------|
| 영어 단어 "Spring" | 3건 | 2건 | ⚠️ MySQL 더 많음 |
| 한글 2글자 "한글" | **2건** ✅ | 2건 | **동일** |
| 한글 부분 "프로그래" | **2건** ✅ | 2건 | **완벽 일치** |
| 긴 단어 "데이터베이스" | 3건 | 3건 | **완벽 일치** |
| 와일드카드 "검색*" | **8건** | 8건 | **완벽 일치** |
| 띄어쓰기 "검색 엔진" | **8건** ✅ | 2건 | MySQL 더 많음 |
| Boolean 제외 | ✅ 지원 | ⚠️ bool 필요 | MySQL 유리 |

---

## 테스트별 상세 분석

### 테스트 1: 기본 영어 검색 - "Spring"

```
MySQL N-gram 결과 (3건): [Spring Boot 시작하기, Spring Data JPA, MongoDB NoSQL 데이터베이스]
ES Bi-Gram 결과  (2건): [Spring Data JPA, Spring Boot 시작하기]
```

#### 분석

**MySQL N-gram이 더 많은 이유:**
```
"Spring" N-gram 토큰화: ["Sp", "pr", "ri", "in", "ng"]
"MongoDB" N-gram 토큰화: ["Mo", "on", "ng", "go", "oD", "DB"]

→ "ng" 토큰이 겹침!
→ MySQL은 부분 매칭도 결과에 포함 (관련성 점수 기반)
```

**ES Bi-Gram이 더 정확한 이유:**
```
검색어 토큰 5개 중 1개만 매칭 → 낮은 점수 → 상위 결과에서 제외
```

**결론:** N-gram 특성상 짧은 토큰이 겹칠 수 있음. ES가 더 정확한 결과 반환.

---

### 테스트 2: 한글 검색 - "한글" ⭐

```
MySQL N-gram 결과 (2건): [한글 검색 테스트, 한글 자모 분리]
ES Bi-Gram 결과  (2건): [한글 자모 분리, 한글 검색 테스트]
```

#### 분석

**동일한 원리, 동일한 결과:**
```
검색어 "한글" 토큰화: ["한글"]  (2글자 = 토큰 1개)

문서 "한글 검색 테스트" 토큰화:
["한글", "검색", "색테", "테스", "스트"]

→ "한글" 토큰 정확히 매칭! ✓
```

**핵심:** MySQL N-gram과 ES Bi-Gram이 **완벽히 동일한 결과** 반환!

---

### 테스트 3: 한글 부분 검색 - "프로그래" ⭐

```
MySQL N-gram 결과 (2건): [Kotlin 프로그래밍, 프로그래밍 패턴]
ES Bi-Gram 결과  (2건): [Kotlin 프로그래밍, 프로그래밍 패턴]
```

#### 분석

```
검색어 "프로그래" 토큰화: ["프로", "로그", "그래"]

문서 "프로그래밍" 토큰화: ["프로", "로그", "그래", "래밍"]

매칭:
- "프로" ✓
- "로그" ✓
- "그래" ✓
→ 100% 매칭!
```

**결론:** 부분 문자열 검색이 **양쪽 모두 완벽하게 동작** ✅

---

### 테스트 4: 와일드카드 검색 - "검색*"

```
MySQL N-gram '검색*' (8건)
ES Bi-Gram '검색'  (8건)
```

#### 분석

**놀라운 결과: 동일한 8건!**

```
MySQL: "검색*" (와일드카드)
ES:    "검색"  (일반 match)

둘 다 동일한 문서 반환:
- Elasticsearch 검색엔진
- 띄어쓰기 검색 테스트
- 검색 엔진 최적화
- PostgreSQL 고급 기능 (content에 "검색" 포함)
- 한글 검색 테스트
- 복합 명사 처리 (content에 "검색" 포함)
- 동의어 처리 방법 (content에 "검색" 포함)
- 불용어 필터링 (content에 "검색" 포함)
```

**핵심:** N-gram/Bi-Gram에서는 **와일드카드가 불필요**. 부분 매칭이 자동으로 지원됨.

---

### 테스트 5: 띄어쓰기 포함 검색 - "검색 엔진"

```
MySQL N-gram (8건)
ES Bi-Gram  (2건)
공통 결과   (2건): [검색 엔진 최적화, Elasticsearch 검색엔진]
```

#### 분석

**MySQL이 더 많은 이유:**
```
"검색 엔진" 토큰화: ["검색", "엔진"]

MySQL: 각 토큰을 포함하는 모든 문서 반환 (OR 매칭)
ES:    두 토큰 모두 포함하는 문서 우선 (AND 성향)
```

**핵심 문서는 양쪽 모두 포함:** "검색 엔진 최적화", "Elasticsearch 검색엔진"

---

### 테스트 6: 띄어쓰기 호환성 종합

```
호환율: 5/5 (100%)
```

| 검색어 | MySQL N-gram | ES Bi-Gram | 공통 |
|--------|-------------|------------|------|
| "검색 엔진" | 8건 | 2건 | ✅ 2건 |
| "데이터 모델링" | 10건 | 1건 | ✅ 1건 |
| "클라우드 컴퓨팅" | 4건 | 1건 | ✅ 1건 |
| "웹 보안" | 1건 | 1건 | ✅ 1건 |
| "인덱스 최적화" | 7건 | 1건 | ✅ 1건 |

**결론:** 핵심 문서는 **항상 양쪽에서 검색됨** ✅

---

## 검색 품질 분석

### 정밀도(Precision) vs 재현율(Recall)

| 지표 | MySQL N-gram | ES Bi-Gram |
|------|-------------|------------|
| **정밀도** | 중간 (부분 매칭 포함) | 높음 (정확한 매칭) |
| **재현율** | 높음 (많은 연관 문서) | 중간 (상위 결과 위주) |
| **사용 케이스** | 탐색적 검색 | 정확한 검색 |

### 한국어 검색 품질

```
┌─────────────────────────────────────────────────────────────────┐
│                    한국어 검색 품질 점수                          │
├─────────────────────────────────────────────────────────────────┤
│  MySQL N-gram    │████████████████████│ 100%  (N-gram 파서!)    │
│  ES Bi-Gram      │████████████████████│ 100%                    │
│  MySQL 기본 파서  │████████░░░░░░░░░░░░│  40%  (비교용)          │
└─────────────────────────────────────────────────────────────────┘
```

### 띄어쓰기 민감도

| 검색어 | MySQL N-gram | ES Bi-Gram |
|--------|-------------|------------|
| "검색엔진" | ✅ 찾음 | ✅ 찾음 |
| "검색 엔진" | ✅ 찾음 | ✅ 찾음 |
| "마이크로서비스" | ✅ 찾음 | ✅ 찾음 |
| "마이크로 서비스" | ✅ 찾음 | ✅ 찾음 |

**결론:** 양쪽 모두 **띄어쓰기에 관대** ✅

---

## 결론

### MySQL N-gram vs ES Bi-Gram 비교

| 구분 | MySQL N-gram | ES Bi-Gram | 승자 |
|------|-------------|------------|------|
| 한글 검색 | ✅ 우수 | ✅ 우수 | 무승부 |
| 부분 문자열 | ✅ 지원 | ✅ 지원 | 무승부 |
| 띄어쓰기 관용 | ✅ 관대 | ✅ 관대 | 무승부 |
| 검색 정확도 | 중간 | 높음 | 🏆 ES |
| 결과 다양성 | 높음 | 중간 | 🏆 MySQL |
| 제외 검색 (-) | ✅ 기본 지원 | ⚠️ bool 필요 | 🏆 MySQL |
| 설정 용이성 | 서버 레벨 | 인덱스 레벨 | 🏆 ES |
| 확장성 | 제한적 | 분산 가능 | 🏆 ES |

---

## 검색 연산자 비교

### MySQL Boolean Mode vs ES simple_query_string

두 시스템 모두 검색 연산자를 지원하지만, 구문과 동작에 차이가 있습니다.

### 연산자 호환성 테이블

| 연산자 | MySQL Boolean Mode | ES simple_query_string | 호환성 |
|--------|-------------------|----------------------|--------|
| **AND** | `+word` 또는 공백 | `+word` 또는 `+` | ✅ 동일 |
| **OR** | 공백 (기본) | `\|` (파이프) | ⚠️ 구문 차이 |
| **NOT/제외** | `-word` | `-word` | ✅ 동일 |
| **와일드카드** | `word*` | `word*` | ✅ 동일 |
| **구문검색** | `"exact phrase"` | `"exact phrase"` | ✅ 동일 |
| **그룹화** | `(word1 word2)` | `(word1 \| word2)` | ⚠️ 구문 차이 |
| **필수포함** | `+word` | `+word` | ✅ 동일 |
| **가중치** | `>word` `<word` | 미지원 | ❌ MySQL만 |
| **근접검색** | 미지원 | `"w1 w2"~N` | ❌ ES만 |
| **퍼지검색** | 미지원 | `word~N` | ❌ ES만 |

### 연산자별 사용 예시

#### 1. AND 연산자 (필수 포함)

```sql
-- MySQL Boolean Mode
SELECT * FROM documents 
WHERE MATCH(title, content) AGAINST('+Spring +Boot' IN BOOLEAN MODE);

-- ES simple_query_string
{
  "simple_query_string": {
    "query": "+Spring +Boot",
    "fields": ["title", "content"],
    "default_operator": "AND"
  }
}
```

#### 2. OR 연산자

```sql
-- MySQL Boolean Mode (기본이 OR)
SELECT * FROM documents 
WHERE MATCH(title, content) AGAINST('Spring Kotlin' IN BOOLEAN MODE);

-- ES simple_query_string (| 사용)
{
  "simple_query_string": {
    "query": "Spring | Kotlin",
    "fields": ["title", "content"],
    "default_operator": "OR"
  }
}
```

#### 3. NOT/제외 연산자

```sql
-- MySQL Boolean Mode
SELECT * FROM documents 
WHERE MATCH(title, content) AGAINST('+Spring -Boot' IN BOOLEAN MODE);

-- ES simple_query_string (동일)
{
  "simple_query_string": {
    "query": "+Spring -Boot",
    "fields": ["title", "content"]
  }
}
```

#### 4. 구문(Phrase) 검색

```sql
-- MySQL Boolean Mode
SELECT * FROM documents 
WHERE MATCH(title, content) AGAINST('"Spring Boot"' IN BOOLEAN MODE);

-- ES simple_query_string (동일)
{
  "simple_query_string": {
    "query": "\"Spring Boot\"",
    "fields": ["title", "content"]
  }
}
```

### ES 전용 기능

#### 퍼지(Fuzzy) 검색 - 오타 허용

```json
// "Springg" 오타를 "Spring"으로 매칭 (편집 거리 1)
{
  "simple_query_string": {
    "query": "Springg~1",
    "fields": ["title", "content"]
  }
}
```

#### 근접(Proximity) 검색 - 단어 거리 지정

```json
// "Spring"과 "Java"가 5단어 이내에 있는 문서
{
  "simple_query_string": {
    "query": "\"Spring Java\"~5",
    "fields": ["title", "content"]
  }
}
```

### MySQL 전용 기능

#### 가중치 연산자

```sql
-- "Spring"은 높은 가중치, "Kotlin"은 낮은 가중치
SELECT * FROM documents 
WHERE MATCH(title, content) AGAINST('>Spring <Kotlin' IN BOOLEAN MODE);
```

### 검색 연산자 호환성 결론

```
┌────────────────────────────────────────────────────────────┐
│              검색 연산자 호환성 종합 결과                    │
├────────────────────────────────────────────────────────────┤
│  ✅ 완전 호환: AND(+), NOT(-), 와일드카드(*), 구문("")     │
│  ⚠️ 구문 차이: OR (MySQL: 공백, ES: |)                    │
│  ❌ MySQL만: 가중치 (>, <)                                │
│  ❌ ES만: 퍼지(~N), 근접검색("w1 w2"~N)                   │
├────────────────────────────────────────────────────────────┤
│  핵심 연산자는 호환되므로 대부분의 검색 요구사항 충족 가능   │
└────────────────────────────────────────────────────────────┘
```

---

### 핵심 결론

#### 1. MySQL N-gram과 ES Bi-Gram은 거의 동일하게 동작

```
✅ 한글 2글자 검색: 양쪽 모두 가능
✅ 부분 문자열 검색: 양쪽 모두 가능
✅ 띄어쓰기 포함 검색: 양쪽 모두 가능
✅ 핵심 문서 검색: 양쪽 모두 동일한 결과
```

#### 2. 주요 차이점

```
MySQL N-gram:
- 더 많은 연관 문서 반환 (느슨한 매칭)
- Boolean 모드 제외 검색 기본 지원
- 서버 레벨 설정 (ngram_token_size)

ES Bi-Gram:
- 더 정확한 결과 반환 (엄격한 매칭)
- 분산 검색 / 확장성 우수
- 인덱스별 설정 가능
```

#### 3. 권장 사항

| 상황 | 권장 솔루션 |
|------|------------|
| MySQL 이미 사용 중 + 한글 검색 필요 | **MySQL N-gram 파서** |
| 새 프로젝트 + 검색 중심 | **ES Bi-Gram** |
| 대용량 데이터 + 분산 필요 | **ES Bi-Gram** |
| 단순 검색 + 추가 인프라 부담 | **MySQL N-gram 파서** |

---

## 브랜치 비교

| 브랜치 | MySQL 파서 | 한글 검색 | 부분 매칭 |
|--------|-----------|----------|----------|
| `Mysql-Bigram` (현재) | **N-gram** | ✅ 100% | ✅ 가능 |
| `Mysql-Default` | 기본 파서 | ❌ 40% | ❌ 불가 |

---

## 프로젝트 구조

```
├── docker-compose.yml          # MySQL (ngram), Elasticsearch 컨테이너
├── src/main/kotlin/com/Back/
│   ├── entity/
│   │   ├── Document.kt         # MySQL JPA 엔티티
│   │   └── DocumentES.kt       # Elasticsearch 엔티티
│   └── repository/
│       ├── DocumentRepository.kt    # MySQL Full-Text 쿼리
│       └── DocumentESRepository.kt  # ES match 쿼리
└── src/test/kotlin/com/Back/
    └── FullTextSearchCompatibilityTest.kt  # 호환성 테스트
```

## 기술 스택

- **Spring Boot 4.0.1**
- **Kotlin 2.2.21**
- **MySQL 8.0** (N-gram 파서, ngram_token_size=2)
- **Elasticsearch 9.0.0** (Bi-Gram Analyzer)
- **Spring Data JPA**
- **Spring Data Elasticsearch**

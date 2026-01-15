# MySQL Full-Text Search (기본 파서) vs Elasticsearch Bi-Gram 호환성 테스트

이 프로젝트는 **MySQL Full-Text Search의 기본 파서**와 **Elasticsearch의 Bi-Gram 분석기**가 얼마나 호환되는지 테스트합니다.
복잡한 쿼리 없이 단순한 `match`/`terms` 쿼리만으로 MySQL Full-Text Search를 대체할 수 있는지 검증합니다.

> 📌 **이 브랜치**: `Mysql-Default` - MySQL 기본 파서 사용
> 
> 다른 브랜치: `Mysql-Bigram` - MySQL N-gram 파서 사용

## 목차
- [실행 방법](#실행-방법)
- [MySQL 기본 파서 원리](#mysql-기본-파서-원리)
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

## MySQL 기본 파서 원리

### 기본 파서란?

MySQL Full-Text Search의 **기본 파서**는 텍스트를 **공백과 구두점** 기준으로 단어 단위로 분리합니다.
영어와 같이 띄어쓰기가 명확한 언어에 최적화되어 있습니다.

### 동작 원리

```
원본 텍스트: "Spring Boot는 Java 기반의 웹 프레임워크입니다"

기본 파서 토큰화:
["Spring", "Boot는", "Java", "기반의", "웹", "프레임워크입니다"]

특징:
- 공백을 기준으로 분리
- 한글 조사가 붙은 단어는 하나의 토큰 ("Boot는", "기반의")
- 부분 문자열 검색 불가
```

### 최소 토큰 크기 제한

```
innodb_ft_min_token_size = 3 (기본값)

→ 3글자 미만 토큰은 인덱스에서 제외!
→ "한글" (2글자) 검색 불가!
```

### 기본 파서의 한계

| 검색어 | 문서 내 표현 | 검색 결과 |
|--------|-------------|----------|
| "Boot" | "Boot는" | ❌ 실패 |
| "한글" | "한글 검색" | ❌ 실패 (2글자) |
| "프레임워크" | "프레임워크입니다" | ❌ 실패 |
| "Spring" | "Spring Boot" | ✅ 성공 |

### 와일드카드를 사용한 부분 검색 (Partial Matching) ⭐

MySQL 기본 파서도 **Boolean Mode에서 와일드카드(`*`)를 사용하면 접두사 검색이 가능**합니다!

```sql
-- 와일드카드 부분 검색
SELECT * FROM documents 
WHERE MATCH(title, content) AGAINST('프로그래*' IN BOOLEAN MODE);

-- 결과: "프로그래밍", "프로그래머" 등 검색됨!
```

#### 테스트 결과

| 검색어 | MySQL 기본 파서 + 와일드카드 | 결과 |
|--------|---------------------------|------|
| `프로그래*` | ✅ 2건 (프로그래밍) | 성공! |
| `Spring*` | ✅ 2건 (Spring Boot, Spring Data) | 성공! |
| `데이터*` | ✅ 7건 (데이터베이스, 데이터 모델링) | 성공! |
| `클라우드*` | ✅ 3건 (클라우드 컴퓨팅) | 성공! |
| `마이크로*` | ✅ 2건 (마이크로서비스) | 성공! |

**성공률: 5/5 (100%)**

#### 와일드카드의 한계

```
✅ 가능: 접두사 검색 (prefix)
   '프로그래*' → "프로그래밍" 찾음

❌ 불가능: 접미사 검색 (suffix)
   '*그래밍' → 지원 안 됨!

❌ 불가능: 중간 검색 (infix)
   '*로그래*' → 지원 안 됨!
```

#### ES Bi-Gram과 비교

| 검색어 | MySQL 와일드카드 | ES Bi-Gram (와일드카드 없이) |
|--------|-----------------|---------------------------|
| `프로그래*` vs `프로그래` | 2건 | 2건 |
| `Spring*` vs `Spring` | 2건 | 2건 |
| `데이터*` vs `데이터` | 7건 | 8건 |
| `클라우드*` vs `클라우드` | 3건 | 3건 |

**결론:** 와일드카드를 사용하면 MySQL 기본 파서도 **접두사 부분 검색은 가능**!
단, ES Bi-Gram은 **와일드카드 없이도 동일한 결과**를 얻을 수 있어 더 편리함.

### Bi-Gram Analyzer

Bi-Gram은 텍스트를 **2글자씩 슬라이딩 윈도우**로 잘라서 토큰을 생성합니다.

```
원본: "데이터베이스"

Bi-Gram 토큰화:
["데이", "이터", "터베", "베이", "이스"]
```

### 장점

```
✅ 2글자부터 검색 가능
✅ 부분 문자열 자동 매칭
✅ 한글/CJK 문자 완벽 지원
✅ 띄어쓰기에 관대
```

---

## 테스트 결과 요약

### 핵심 지표

```
┌─────────────────────────────────────────────────────────────────┐
│                    테스트 결과 요약                               │
├─────────────────────────────────────────────────────────────────┤
│  전체 테스트: 19건 / 통과: 19건 / 실패: 0건                        │
├─────────────────────────────────────────────────────────────────┤
│  한글 검색 호환율:        40% (MySQL 기본 파서 한계)               │
│  띄어쓰기 포함 검색 호환율: 60% (3/5 케이스)                       │
│  영어 검색 호환율:        100%                                   │
└─────────────────────────────────────────────────────────────────┘
```

### 검색 유형별 결과

| 검색 유형 | MySQL 기본 파서 | ES Bi-Gram | 결과 |
|----------|----------------|------------|------|
| 영어 단어 "Spring" | 2건 | 2건 | ✅ **동일** |
| 한글 2글자 "한글" | **0건** ❌ | 2건 | **ES 압승** |
| 한글 부분 "프로그래" (와일드카드 없이) | **0건** ❌ | 2건 | **ES 압승** |
| 한글 부분 "프로그래*" (와일드카드) | **2건** ✅ | 2건 | ✅ **동일!** |
| 긴 단어 "데이터베이스" | 3건 | 3건 | ✅ **동일** |
| 와일드카드 "검색*" | 4건 | 8건 | ES 더 많음 |
| 띄어쓰기 "검색 엔진" | **0건** ❌ | 2건 | **ES 압승** |
| Boolean 제외 | ✅ 지원 | ⚠️ bool 필요 | MySQL 유리 |

---

## 테스트별 상세 분석

### 테스트 1: 기본 영어 검색 - "Spring"

```
MySQL 기본파서 결과 (2건): [Spring Boot 시작하기, Spring Data JPA]
ES Bi-Gram 결과   (2건): [Spring Data JPA, Spring Boot 시작하기]
```

#### 분석

**동일한 결과!**
- "Spring"은 공백으로 분리된 완전한 단어
- 기본 파서에서도 정확히 매칭됨

**결론:** 영어 완전 단어 검색은 **양쪽 동일** ✅

---

### 테스트 2: 한글 검색 - "한글" ⚠️

```
MySQL 기본파서 결과 (0건): []
ES Bi-Gram 결과   (2건): [한글 자모 분리, 한글 검색 테스트]
```

#### 분석

**MySQL 기본 파서 실패 원인:**
```
innodb_ft_min_token_size = 3 (기본값)

"한글" = 2글자 → 인덱스에서 제외됨!
→ 검색 결과 0건
```

**ES Bi-Gram 성공:**
```
검색어 "한글" → 토큰 ["한글"]
문서에서 "한글" 토큰 찾음 → 매칭 성공!
```

**결론:** 2글자 한글 검색은 **MySQL 기본 파서 불가** ❌

---

### 테스트 3: 한글 부분 검색 - "프로그래" ⚠️

```
MySQL 기본파서 결과 (0건): []
ES Bi-Gram 결과   (2건): [Kotlin 프로그래밍, 프로그래밍 패턴]
```

#### 분석

**MySQL 기본 파서 실패 원인:**
```
문서 "프로그래밍" → 토큰 ["프로그래밍"]
검색어 "프로그래" ≠ "프로그래밍"
→ 완전 일치가 아니므로 매칭 실패!
```

**ES Bi-Gram 성공:**
```
검색어 "프로그래" → 토큰 ["프로", "로그", "그래"]
문서 "프로그래밍" → 토큰 ["프로", "로그", "그래", "래밍"]

매칭: "프로" ✓, "로그" ✓, "그래" ✓
→ 100% 매칭!
```

**결론:** 부분 문자열 검색은 **MySQL 기본 파서 불가** ❌

---

### 테스트 4: 완전한 긴 단어 - "데이터베이스"

```
MySQL 기본파서 결과 (3건): [데이터베이스 설계, MongoDB NoSQL 데이터베이스, 데이터베이스 트랜잭션]
ES Bi-Gram 결과   (3건): [데이터베이스 설계, MongoDB NoSQL 데이터베이스, 데이터베이스 트랜잭션]
```

#### 분석

**양쪽 동일한 이유:**
```
"데이터베이스" = 7글자 > 3글자 (최소 토큰 크기)
→ 기본 파서에서도 인덱싱됨!

문서에서 "데이터베이스"가 완전한 토큰으로 존재
→ 완전 일치 매칭 성공!
```

**결론:** 3글자 이상 완전한 단어는 **양쪽 동일** ✅

---

### 테스트 5: 와일드카드 검색 - "검색*"

```
MySQL 기본파서 '검색*' (4건)
ES Bi-Gram '검색'     (8건)
```

#### 분석

**MySQL 기본 파서 (4건):**
```
"검색*" → "검색"으로 시작하는 토큰만
- "검색엔진" ✓
- "검색" ✓ (띄어쓰기 있는 경우만)
```

**ES Bi-Gram (8건):**
```
"검색" → 토큰 ["검색"]
위치에 상관없이 "검색" 토큰 포함하면 매칭
```

**결론:** ES가 **더 유연한 검색** 제공

---

### 테스트 6: 띄어쓰기 포함 검색 - "검색 엔진" ⚠️

```
MySQL 기본파서 (0건): []
ES Bi-Gram   (2건): [검색 엔진 최적화, Elasticsearch 검색엔진]
```

#### 분석

**MySQL 기본 파서 실패:**
```
"검색 엔진" → 토큰 ["검색", "엔진"]
각각 2글자 → innodb_ft_min_token_size(3) 미만!
→ 둘 다 인덱스에서 제외 → 결과 0건
```

**ES Bi-Gram 성공:**
```
"검색 엔진" → 토큰 ["검색", "엔진"]
문서에서 두 토큰 모두 찾음 → 매칭 성공!
```

**결론:** 2글자 한글 조합 검색은 **MySQL 기본 파서 불가** ❌

---

## 검색 품질 분석

### 한국어 검색 품질

```
┌─────────────────────────────────────────────────────────────────┐
│                    한국어 검색 품질 점수                          │
├─────────────────────────────────────────────────────────────────┤
│  MySQL 기본 (일반)    │████████░░░░░░░░░░░░│  40%  ❌ 한계 명확  │
│  MySQL 기본 (와일드)   │████████████████░░░░│  80%  ⚠️ 접두사만  │
│  ES Bi-Gram          │████████████████████│ 100%  ✅ 우수      │
│  MySQL N-gram        │████████████████████│ 100%  (비교용)     │
└─────────────────────────────────────────────────────────────────┘
```

### 검색 시나리오별 성공률

| 시나리오 | MySQL 기본 (일반) | MySQL 기본 (와일드카드) | ES Bi-Gram |
|---------|------------------|----------------------|------------|
| 2글자 한글 검색 | 0% (0/3) | 0% (0/3) ❌ | 100% (3/3) |
| 3글자+ 한글 검색 | 100% (2/2) | 100% (2/2) | 100% (2/2) |
| 접두사 부분 검색 | 0% (0/5) | **100% (5/5)** ✅ | 100% (5/5) |
| 중간/접미사 검색 | 0% | 0% ❌ | 100% |
| 영어 단어 검색 | 100% (2/2) | 100% (2/2) | 100% (2/2) |

### 정밀도(Precision) vs 재현율(Recall)

| 지표 | MySQL 기본 (일반) | MySQL 기본 (와일드카드) | ES Bi-Gram |
|------|------------------|----------------------|------------|
| **정밀도** | 높음 (완전 일치만) | 높음 | 높음 |
| **재현율** | **낮음** (한글 실패) | **중간** (접두사만) | 높음 |
| **한글 지원** | ❌ 40% | ⚠️ 80% | ✅ 100% |

---

## 결론

### MySQL 기본 파서 vs ES Bi-Gram 비교

| 구분 | MySQL 기본 (일반) | MySQL 기본 (와일드카드) | ES Bi-Gram | 승자 |
|------|------------------|----------------------|------------|------|
| 영어 검색 | ✅ 우수 | ✅ 우수 | ✅ 우수 | 무승부 |
| 한글 2글자 | ❌ 불가 | ❌ 불가 | ✅ 가능 | 🏆 **ES** |
| 접두사 검색 | ❌ 불가 | ✅ 가능 | ✅ 가능 | 무승부 |
| 중간/접미사 검색 | ❌ 불가 | ❌ 불가 | ✅ 가능 | 🏆 **ES** |
| 띄어쓰기 관용 | ❌ 제한적 | ❌ 제한적 | ✅ 관대 | 🏆 **ES** |
| 제외 검색 (-) | ✅ 기본 지원 | ✅ 기본 지원 | ⚠️ bool 필요 | 🏆 MySQL |
| 인덱스 크기 | 작음 | 작음 | 큼 | 🏆 MySQL |
| 설정 복잡도 | 단순 | 단순 | 중간 | 🏆 MySQL |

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

#### 1. MySQL 기본 파서의 한계와 극복 방법

```
❌ 2글자 토큰 검색 불가 (innodb_ft_min_token_size=3)
❌ 중간/접미사 부분 검색 불가 (*검색*, *검색)
❌ 한글 조사 붙은 단어 검색 어려움
✅ 와일드카드로 접두사 검색 가능 (검색*)
```

#### 2. 와일드카드 사용 시 주의사항

```sql
-- ✅ 가능: 접두사(Prefix) 검색
MATCH(title, content) AGAINST('프로그래*' IN BOOLEAN MODE)

-- ❌ 불가능: 접미사(Suffix) 검색
MATCH(title, content) AGAINST('*그래밍' IN BOOLEAN MODE)

-- ❌ 불가능: 중간(Infix) 검색
MATCH(title, content) AGAINST('*로그래*' IN BOOLEAN MODE)
```

#### 3. ES Bi-Gram의 강점

```
✅ 2글자부터 검색 가능
✅ 접두사/중간/접미사 모든 부분 검색 가능
✅ 한글/CJK 문자 완벽 지원
✅ 띄어쓰기에 관대
```

#### 4. 권장 사항

| 상황 | 권장 솔루션 |
|------|------------|
| 영어 전용 서비스 | MySQL 기본 파서 OK |
| 한글 + 접두사 검색만 | MySQL 기본 파서 + 와일드카드 가능 |
| 한글 + 다양한 부분 검색 | **ES Bi-Gram 권장** 또는 **MySQL N-gram** |
| 2글자 검색 필요 | **ES Bi-Gram 권장** 또는 **MySQL N-gram** |
| 추가 인프라 부담 원치 않음 | **MySQL N-gram 파서** |

---

## 브랜치 비교

| 브랜치 | MySQL 파서 | 한글 검색 | 부분 매칭 |
|--------|-----------|----------|----------|
| `Mysql-Default` (현재) | **기본 파서** | ❌ 40% | ❌ 불가 |
| `Mysql-Bigram` | N-gram | ✅ 100% | ✅ 가능 |

### N-gram 파서로 전환하려면?

```sql
-- 기본 파서 (현재)
ALTER TABLE documents ADD FULLTEXT INDEX ft_idx (title, content);

-- N-gram 파서로 변경 (Mysql-Bigram 브랜치 참고)
ALTER TABLE documents ADD FULLTEXT INDEX ft_idx (title, content) WITH PARSER ngram;
```

---

## 프로젝트 구조

```
├── docker-compose.yml          # MySQL, Elasticsearch 컨테이너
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
- **MySQL 8.0** (기본 파서 Full-Text Search)
- **Elasticsearch 9.0.0** (Bi-Gram Analyzer)
- **Spring Data JPA**
- **Spring Data Elasticsearch**

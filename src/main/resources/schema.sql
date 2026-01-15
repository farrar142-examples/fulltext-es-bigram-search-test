-- Full-Text Index 생성 (ngram parser 사용 - 한글/CJK 지원)
ALTER TABLE documents ADD FULLTEXT INDEX ft_title_content (title, content) WITH PARSER ngram;
ALTER TABLE documents ADD FULLTEXT INDEX ft_title (title) WITH PARSER ngram;
ALTER TABLE documents ADD FULLTEXT INDEX ft_content (content) WITH PARSER ngram;

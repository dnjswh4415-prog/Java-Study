package com.example.studycoach.official;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.*;

/** Read-only, packaged short quotations. No HTTP client, database or model is used. */
@Service
public class OfficialEvidenceService {
    public static final String LIMITATION = "공식 문서 8건의 선택 발췌 12개만 편집 키워드로 찾습니다. " +
            "키워드 일치는 질문에 답할 충분한 근거라는 뜻이 아닙니다. 전체 원문 검색·의미 검색·RAG 답변·사실 검증은 아닙니다.";
    private static final Map<String, Policy> POLICIES = Map.of(
            "JAVA21-LIST", new Policy("Java SE 21", "https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/List.html#unmodifiable"),
            "SPRING6212-TX", new Policy("Spring Framework 6.2.12", "https://github.com/spring-projects/spring-framework/blob/e354390837e62c77a7ac386960df33fb357724b8/framework-docs/modules/ROOT/pages/data-access/transaction/declarative/rolling-back.adoc"),
            "PG17-GROUP", new Policy("PostgreSQL 17", "https://www.postgresql.org/docs/17/queries-table-expressions.html#QUERIES-GROUP"),
            "PG17-MULTICOLUMN", new Policy("PostgreSQL 17", "https://www.postgresql.org/docs/17/indexes-multicolumn.html#INDEXES-MULTICOLUMN"),
            "SPRING6212-DI", new Policy("Spring Framework 6.2.12", "https://github.com/spring-projects/spring-framework/blob/e354390837e62c77a7ac386960df33fb357724b8/framework-docs/modules/ROOT/pages/core/beans/dependencies/factory-collaborators.adoc"),
            "SPRING6212-TXPROXY", new Policy("Spring Framework 6.2.12", "https://github.com/spring-projects/spring-framework/blob/e354390837e62c77a7ac386960df33fb357724b8/framework-docs/modules/ROOT/pages/data-access/transaction/declarative/annotations.adoc"),
            "PG17-COUNT", new Policy("PostgreSQL 17", "https://www.postgresql.org/docs/17/functions-aggregate.html#FUNCTIONS-AGGREGATE-TABLE"),
            "PG17-FK", new Policy("PostgreSQL 17", "https://www.postgresql.org/docs/17/ddl-constraints.html#DDL-CONSTRAINTS-FK"));
    private final String corpusVersion;
    private final List<SourceInfo> sources;
    private final Map<String, List<Ref>> keywordIndex;

    @Autowired
    public OfficialEvidenceService(ObjectMapper mapper) { this(load(mapper)); }

    OfficialEvidenceService(Corpus corpus) {
        require(corpus != null && present(corpus.version()) && "plain-text-whitespace-v1".equals(corpus.normalization()));
        require(corpus.documents() != null && !corpus.documents().isEmpty());
        var sourceIds = new HashSet<String>();
        var paragraphIds = new HashSet<String>();
        var metadata = new ArrayList<SourceInfo>();
        var index = new TreeMap<String, List<Ref>>();
        for (Document doc : corpus.documents()) {
            require(doc != null && present(doc.sourceId()) && sourceIds.add(doc.sourceId()));
            Policy policy = POLICIES.get(doc.sourceId());
            require(policy != null && policy.url().equals(doc.sourceUrl()) && policy.version().equals(doc.documentVersion()));
            require(present(doc.title()) && present(doc.versionNote()) && present(doc.attribution()) && present(doc.retrievedOn()));
            try { LocalDate.parse(doc.retrievedOn()); } catch (RuntimeException e) { throw invalid(); }
            require(doc.paragraphs() != null && !doc.paragraphs().isEmpty() && doc.paragraphs().size() <= 10);
            for (Paragraph p : doc.paragraphs()) {
                require(p != null && present(p.id()) && p.id().startsWith(doc.sourceId() + "-") && paragraphIds.add(p.id()));
                require(present(p.section()) && present(p.locator()) && present(p.quote()) && p.quote().length() <= 1600);
                require(p.quote().equals(canonicalQuote(p.quote())) && sha256(p.quote()).equals(p.textSha256()));
                require(p.keywords() != null && !p.keywords().isEmpty() && p.keywords().size() <= 24);
                var aliases = new HashSet<String>();
                for (String raw : p.keywords()) {
                    require(present(raw) && raw.length() <= 80);
                    String key = normalizeQuery(raw);
                    require(!key.isBlank() && aliases.add(key));
                    index.computeIfAbsent(key, ignored -> new ArrayList<>()).add(new Ref(doc, p));
                }
            }
            metadata.add(new SourceInfo(doc.sourceId(), doc.title(), doc.documentVersion(), doc.versionNote(),
                    doc.sourceUrl(), doc.retrievedOn(), doc.attribution(), doc.paragraphs().size()));
        }
        require(sourceIds.equals(POLICIES.keySet()));
        corpusVersion = corpus.version();
        sources = List.copyOf(metadata);
        var frozen = new TreeMap<String, List<Ref>>();
        index.forEach((key, refs) -> frozen.put(key, List.copyOf(refs)));
        keywordIndex = Collections.unmodifiableMap(frozen);
    }

    public Catalog catalog() {
        return new Catalog(corpusVersion, sources, sources.stream().mapToInt(SourceInfo::excerptCount).sum(), LIMITATION);
    }

    public SearchResult search(String query, String sourceId, int limit) {
        if (query == null || query.isBlank() || query.length() > 160 || query.chars().anyMatch(Character::isISOControl)
                || limit < 1 || limit > 10 || (sourceId != null && !POLICIES.containsKey(sourceId))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어 1~160자, 등록된 출처와 limit 1~10을 사용하세요.");
        }
        String normalized = normalizeQuery(query);
        if (normalized.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색 키워드를 입력하세요.");
        String scopeNotice = EvidenceQueryRules.scopeNotice(normalized);
        boolean incompatible = EvidenceQueryRules.incompatibleTopic(normalized);
        var matches = new HashMap<Ref, List<String>>();
        keywordIndex.forEach((alias, refs) -> {
            if (!incompatible && matchesAlias(normalized, alias)) for (Ref ref : refs) {
                if (sourceId == null || sourceId.equals(ref.doc().sourceId()))
                    matches.computeIfAbsent(ref, ignored -> new ArrayList<>()).add(alias);
            }
        });
        List<Hit> hits = matches.entrySet().stream().map(entry -> {
            Document d = entry.getKey().doc();
            Paragraph p = entry.getKey().paragraph();
            return new Hit(p.id(), d.sourceId(), d.title(), d.documentVersion(), d.versionNote(), d.sourceUrl(),
                    d.retrievedOn(), d.attribution(), p.section(), p.locator(), p.quote(), p.textSha256(),
                    List.copyOf(entry.getValue()), entry.getValue().size());
        }).sorted(Comparator.comparingInt(Hit::keywordHits).reversed().thenComparing(Hit::excerptId)).toList();
        return new SearchResult(query.strip(), corpusVersion, "CURATED_ALIAS_INDEX_V2", hits.size(),
                hits.stream().limit(limit).toList(), false, LIMITATION,
                !hits.isEmpty() && scopeNotice.isEmpty(), scopeNotice);
    }

    private static boolean matchesAlias(String query, String alias) {
        return EvidenceQueryRules.matches(query, alias);
    }
    private static String normalizeQuery(String value) {
        return EvidenceQueryRules.normalize(value);
    }
    static String canonicalQuote(String value) { return value.strip().replaceAll("(?U)\\s+", " "); }
    static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static Corpus load(ObjectMapper mapper) {
        try (var stream = new ClassPathResource("official-evidence/corpus.json").getInputStream()) {
            return mapper.readValue(stream, Corpus.class);
        } catch (IOException e) { throw new IllegalStateException("공식 원문 발췌 자료를 읽지 못했습니다.", e); }
    }
    private static boolean present(String value) { return value != null && !value.isBlank(); }
    private static void require(boolean condition) { if (!condition) throw invalid(); }
    private static IllegalStateException invalid() { return new IllegalStateException("공식 원문 발췌의 버전·출처·중복·해시를 확인하세요."); }

    record Policy(String version, String url) {}
    record Corpus(String version, String normalization, List<Document> documents) {}
    record Document(String sourceId, String title, String documentVersion, String versionNote, String sourceUrl,
                    String retrievedOn, String attribution, List<Paragraph> paragraphs) {}
    record Paragraph(String id, String section, String locator, String quote, String textSha256, List<String> keywords) {}
    record Ref(Document doc, Paragraph paragraph) {}
    public record SourceInfo(String sourceId, String title, String documentVersion, String versionNote, String sourceUrl,
                             String retrievedOn, String attribution, int excerptCount) {}
    public record Catalog(String corpusVersion, List<SourceInfo> sources, int excerptCount, String limitation) {}
    public record Hit(String excerptId, String sourceId, String title, String documentVersion, String versionNote,
                      String sourceUrl, String retrievedOn, String attribution, String section, String locator,
                      String quote, String textSha256, List<String> matchedKeywords, int keywordHits) {}
    public record SearchResult(String query, String corpusVersion, String retrievalMethod, int totalMatches,
                               List<Hit> items, boolean answerGenerated, String limitation,
                               boolean explanationAllowed, String scopeNotice) {}
}

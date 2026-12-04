package com.example.studycoach.official;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Small, explicit lexical rules. Neither semantic retrieval nor a security boundary. */
final class EvidenceQueryRules {
    static final String VERSION = "curated-alias-v2";
    private static final String WORD = "[\\p{L}\\p{N}._-]";
    private static final String PARTICLES = "(?:으로는|에서는|으로|에서|에는|이랑|이나|이란|처럼|까지|부터|보다|조차|은|는|이|가|을|를|의|와|과|에|로|도|만|랑|나|란)?";
    private EvidenceQueryRules() {}

    static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}._-]+", " ").strip();
    }

    static boolean matches(String query, String alias) {
        // Explicit particles allow HAVING과 / List.copyOf는, but not playlist / somewhere.
        return Pattern.compile("(?<!" + WORD + ")" + Pattern.quote(alias) + PARTICLES + "(?!" + WORD + ")")
                .matcher(query).find();
    }

    static boolean incompatibleTopic(String query) {
        return matches(query, "python") || matches(query, "파이썬")
                || matches(query, "javascript") || matches(query, "자바스크립트")
                || query.contains("인덱스 펀드") || query.contains("인덱스펀드")
                || query.contains("수익률") || query.contains("플레이리스트")
                || query.contains("음악 앱");
    }

    static String scopeNotice(String query) {
        if (incompatibleTopic(query))
            return "수록 자료와 다른 언어·금융·음악 주제의 명시적 표현을 감지해 검색/설명을 제한했습니다. "
                    + "단순 키워드 규칙이라 비교 질문도 제한할 수 있으며, 의미 판정이나 완전한 방어가 아닙니다.";
        if (matches(query, "h2"))
            return "이 코퍼스의 DB 원문은 PostgreSQL 17입니다. H2 질문의 로컬 설명은 제한하고 관련 발췌만 표시합니다. "
                    + "H2와 PostgreSQL의 동작·성능이 같다는 뜻이 아닙니다.";
        return "";
    }
}

# Java Study Coach V2 (시제품)

> 공유 대화에서 V1~V8의 상세 명세를 확인할 수 없어, V1=학습 문제/기록, V2=이유 쓰기/간격 복습으로 **임시 정의**했습니다.

## 기능
- V1: Java·Spring·DB 문제 9개, 해설, H2 파일 DB 풀이 기록, 25분 타이머.
- V2: 답을 고른 이유 기록, 복습 일정, 복습할 문제 목록, 복습 우선 출제, 주제별 진도.
- 오답은 1일 뒤, 연속 정답은 2→5→14일 뒤 복습합니다. 오답 시 연속 정답 수 초기화.
- AI/Multi AI, RAG/BFS, 로그인, 실제 앱 차단은 아직 없습니다. 인터넷에 공개 배포하지 마세요.

## 실행
Java 21과 Maven 3.9+ 준비 후 프로젝트 루트에서:

```bash
mvn test
mvn spring-boot:run
```

`http://127.0.0.1:8080/` 접속. 학습 기록은 실행 폴더의 `study-coach-db.mv.db` 파일에 저장됩니다. 서버는 로컬(127.0.0.1)에서만 열립니다.

**V1 데이터 이전:** V1을 종료한 뒤 DB 파일을 백업해 V2 실행 폴더로 복사하세요. V2 실행 시 기존 풀이를 유지하며 필요한 컬럼/테이블을 추가합니다. 이전 풀이에는 복습 일정·이유가 없고 새 풀이부터 기록됩니다.

## API
- `GET /api/topics`: 주제 목록
- `GET /api/topics/{topicId}/next`: 기한 지난 복습 → 안 푼 문제 → 나머지 순서 (정답 비공개)
- `POST /api/attempts`: `{"questionId":101,"choice":1,"reason":"매개변수로 구별합니다"}` → 채점/해설/다음 복습일. V1 호환을 위해 API의 reason은 선택, 화면에서는 필수.
- `GET /api/reviews/due`: 지금 복습할 문제 (정답 비공개)
- `GET /api/progress`: 전체/주제별 풀이·정답·복습 건수

테스트는 `src/test/`에 있고, `.github/workflows/ci.yml`이 GitHub Actions에서 Java 21 테스트를 실행합니다. 학교 AI API는 공식 연동 문서를 확인한 뒤 설계하세요.

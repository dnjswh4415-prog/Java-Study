# 15차 통합 학습
- 홈 일일 계획(30~120분, 15분 단위): 기한이 된 복습, BFS 선수 개념, 목표 구현/전문 실습, 면접. 날짜별 스냅샷 및 수동 활동 체크. 7일 활동 표시/기존 집중 세션 기록/공통 AI 예산. 활동 체크 및 타이머 완료는 실제 숙련도 또는 집중 시간 인증이 아님. 확장 프로그램 별도 설치, 사용자가 설정한 차단만 적용.
- 모든 실제 Ollama/GPT/Claude/bge-m3 게이트웨이에 공통 일일 시도 한도(기본 60/12/60), 기능별 한도 유지. AI_LOCAL_DAILY_LIMIT, AI_CLOUD_DAILY_LIMIT, AI_EMBED_DAILY_LIMIT. 실패한 시도 포함, 보고된 토큰만 합산. 외부 API 가격/학교 크레딧과 동일한 단위가 아님. 설정 0으로 차단. DB 날짜는 로컬 서버 기준.
- 면접: 첫 답변을 바탕으로 선택형 로컬 AI 꼬리 질문(세션당 1회, 일일 5회 및 공통 한도). 근거 ID/JSON 형식 검증, 기존 준비 질문 유지 fallback, 답변한 질문 변경 금지. 의미 사실성 미검증 표시.
- H2 파일 DB 백업: 홈에서 동의 후 H2 BACKUP TO로 서버 로컬 study-backups/snapshot-*/에 ZIP과 SHA-256 생성. Git 제외. Python 3.11+로 `python scripts/verification/restore_study_backup.py --backup study-backups/snapshot-... --destination restored-study` 실행하면 새 폴더에만 복구한다. 원본 DB와 백업 삭제/덮어쓰기 없음. 실행 중인 DB 파일을 직접 복사하지 않는다. 복구본 검증 후 서버 종료, 원본 보존 상태에서 SPRING_DATASOURCE_URL=jdbc:h2:file:./restored-study/study-coach-db 설정 후 실행 가능. 브라우저 임시 초안/확장 설정, MySQL 실습 데이터 및 외부 키는 백업 대상 아님. 해시는 우발적 손상 검사이며 공격자 서명 검증은 아님. 백업 파일에 개인정보 포함 가능.
- 학교 Multi AI: 한경국립대 공식 공지에서 플랫폼·크레딧 확인, 학생용 외부 API 주소/키/권한은 미확인. 학교 안내에 따른 공식 API 계약 확인 전 연결하지 않는다. 실제 PC의 Ollama/bge-m3 및 GPT/Claude/PG 네트워크 호출은 별도 검증 필요.
- PG 전액 테스트 취소·조회·관리자 웹훅 재현 추가. 외부 공개 웹훅, 실결제, 부분 취소, 자동 재고 보상, 운영 보안은 범위 밖.

- 꼬리 답변에 화면에 보이는 질문을 함께 전달하고 DB의 현재 질문과 비교합니다. 다른 탭에서 AI 질문이 변경된 경우 이전 질문에 대한 제출을 거부합니다.

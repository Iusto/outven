# Outven

Outven은 게임 게시판, 댓글·추천, 회원 관리, 챔피언·스킨 정보를 제공하는 Spring MVC 웹 애플리케이션입니다. 2024년 2월 비전공자 중심의 4인 교육 팀 프로젝트로 시작했습니다. 팀 개발 종료 후 약 한 달 동안 개인 리팩토링을 진행했고, 2025년 5월에는 인기 게시글 조회에 Redis 캐시를 추가했습니다. [일본어 문서](README.ja.md)

## 게시판 리팩토링

팀 개발 당시에는 게시판마다 컨트롤러와 Mustache 화면이 따로 있었습니다. 이후 자유·팁·패치 등 9가지 게시판 유형을 공통 `BoardController`에서 카테고리로 연결했습니다. 목록과 검색은 같은 흐름을 사용하고 이미지 게시판에는 전용 화면을 유지했습니다. 헤더·내비게이션·푸터는 Thymeleaf Fragment로 공유합니다. [게시판 컨트롤러](outven/src/main/java/com/example/outven/controller/BoardController.java) · [공통 레이아웃](outven/src/main/resources/templates/layouts)

| 소스 파일 비교 | 팀 개발본 | 개인 리팩토링 후 공개본 |
|---|---:|---:|
| `controller` 패키지 바로 아래 Java 파일 | 15 | 11 |
| `templates/` 아래 템플릿 파일 | Mustache 104 | HTML 35 |

팀 개발본과 공개 커밋 `9f899ac`의 동일한 소스 디렉터리를 비교했습니다. 템플릿에는 공통 조각을 포함하고 빌드 복사본은 제외했습니다. [리팩토링 후 공개본](https://github.com/Iusto/outven/tree/9f899acb99d247f9fb8231eb305441337e4d9a5b)

## 구현

- **게시판 조회** — 목록은 카테고리별로 페이지를 나누고, 상세 화면에서는 댓글을 별도 페이지로 조회합니다. 인기 글은 Redis에서 먼저 읽고, 캐시가 비어 있으면 DB에서 조회수 상위 10건을 가져와 30초 동안 저장합니다. [게시판 서비스](outven/src/main/java/com/example/outven/service/BoardService.java) · [게시글 저장소](outven/src/main/java/com/example/outven/repository/BoardRepository.java)
- **회원과 관리자** — 가입 시 이메일을 확인하고 비밀번호는 BCrypt 해시로 저장합니다. 비밀번호 복구 코드는 해당 회원에게만 유효하며 한 번만 쓸 수 있습니다. 비밀번호 재설정, 관리자 권한 변경, 계정 정지는 기존 로그인 세션에도 반영됩니다. 관리자 기능과 게시글 작성·수정은 로그인한 회원의 권한으로 판단합니다. [보안 설정](outven/src/main/java/com/example/outven/service/security/SecurityConfig.java) · [계정 회귀 테스트](outven/src/test/java/com/example/outven/AccountFlowTests.java) · [권한 회귀 테스트](outven/src/test/java/com/example/outven/SecurityFlowTests.java)
- **파일과 오류 응답** — 게시글 작성·수정 시 파일 쓰기는 `FileService`가 맡습니다. 공통 `@ControllerAdvice`는 잘못된 요청 인자와 서버 예외를 HTTP 400·500 응답으로 변환합니다. [파일 서비스](outven/src/main/java/com/example/outven/service/FileService.java) · [공통 예외 처리](outven/src/main/java/com/example/outven/exception/GlobalExceptionHandler.java)

## 빌드와 실행

Java 17, Spring Boot 4.0.10, Spring Data JPA/Hibernate, Oracle 18c XE, Redis, Thymeleaf와 Bootstrap을 사용합니다. Gradle Wrapper 8.14.8이 테스트와 WAR 패키징을 수행합니다. 루트에서 다음과 같이 실행합니다.

```powershell
cd outven
.\gradlew.bat clean build
```

Linux·macOS에서는 같은 디렉터리에서 `./gradlew clean build`를 실행합니다. 빌드 결과는 `outven/build/libs/`에 생성됩니다. 일반 WAR는 Tomcat 11 등 Servlet 6.1 이상 외장 컨테이너에 배포할 수 있고 실행형 WAR는 `java -jar`로 기동할 수 있습니다. 컨텍스트·기능 테스트는 격리된 테스트 프로필을 사용합니다. 실제 앱을 기동하기 전에는 대상 데이터베이스 스키마와 런타임 설정을 준비해야 합니다. [빌드 설정](outven/build.gradle) · [런타임 설정](docs/runtime-configuration.md)

Outven은 현재 운영하지 않는 포트폴리오입니다. Spring Boot 3.2.2에서 4.0.10으로 올렸습니다. 4.0.10은 두 보안 공지에서 4.0 계열의 공개 수정 버전으로 지정한 릴리스입니다. [CVE-2026-59414](https://spring.io/security/cve-2026-59414/) · [CVE-2026-59411](https://spring.io/security/cve-2026-59411/)

| 검증 환경 | 확인한 동작 |
|---|---|
| Java 17 · H2 | `clean build`에서 회귀 테스트 26건 통과. GitHub Actions에서도 PR과 푸시마다 같은 빌드로 WAR를 생성합니다. [빌드 워크플로](.github/workflows/build.yml) |
| 격리된 Oracle 18c XE | 회원 흐름 9건과 게시판·조회 5건, 총 14건 통과. 기본 → `demo` → `demo` 순서로 기동했을 때 게시글 수는 0 → 10 → 10건이었습니다. [Oracle 검증 기록](docs/ORACLE-VERIFICATION.md) |
| 외장 Tomcat 11.0.29 · 로컬 SMTP | 일반 WAR와 실행형 WAR에서 가입과 비밀번호 재설정을 확인했습니다. Chrome에서 `/outven` 경로로 이미지 게시글을 작성하고 내려받은 이미지가 원본과 같은지도 확인했습니다. |

## Oracle 검증과 홈 조회 개선

로컬 Oracle 18c XE 18.4의 빈 스키마에 DDL을 적용해 테이블을 생성했습니다. Hibernate 매핑 검증을 통과했고 게시글·댓글·추천의 저장·조회·삭제를 확인했습니다. [Oracle 검증 기록과 재현 방법](docs/ORACLE-VERIFICATION.md)

홈 화면의 여섯 목록에는 전체 페이지 수가 필요하지 않아, 각 목록의 전체 건수를 세는 쿼리를 제거했습니다. 같은 Oracle에서 합성 게시글 500건을 사용해 기존 방식과 변경 방식을 10쌍 예열한 뒤 40쌍을 교대로 측정했습니다. 두 방식은 같은 게시글 52건을 같은 순서로 반환했습니다. 표의 시간은 여섯 목록을 DB에서 읽은 구간입니다. [조회 변경과 H2 비교](docs/home-board-queries.md)

| 홈 목록 조회 | 변경 전 | 변경 후 |
|---|---:|---:|
| SQL 실행 수 | 12회 | 6회 |
| 조회 시간 중앙값 | 17.701 ms | 13.394 ms |
| 조회 시간 95번째 백분위수 | 30.092 ms | 24.982 ms |

## 구조도와 데이터베이스

다음 그림은 팀 개발과 개인 리팩토링 당시의 설계 자료입니다. 새 테스트 환경을 구성할 때는 저장소의 DDL과 마이그레이션을 기준으로 사용합니다. [Oracle 테이블 정의](oracle_ddl_OutvenDB.sql) · [스키마 변경 이력](db/migrations)

![Outven 아키텍처](docs/architecture.png)

![Outven ERD](docs/erd.png)

## 회고

처음에는 팀원들과 백엔드 개발과 MVC 구조를 익히는 데 집중했습니다. 이후 게시판마다 같은 수정을 반복하면서, 유형별 화면과 검색 조건을 어디까지 공유할 수 있는지 살피고 인증과 파일 처리 책임을 컨트롤러 밖으로 옮겼습니다. 약 한 달의 개인 리팩토링을 마치면서 혼자서도 웹 프로젝트를 끝까지 완성할 수 있다는 자신감을 얻었습니다. 이 경험은 후속 프로젝트인 ‘별 헤는 밤’의 구조 설계와 인증 기능 확장에도 활용했습니다.

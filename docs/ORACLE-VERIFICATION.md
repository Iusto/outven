# Oracle XE 재현 및 검증

2026-12-04에 Oracle Database 18c XE 18.4.0.0.0의 XEPDB1, Spring Boot 4.0.10, ojdbc8 19.33.0.0, Hibernate OracleLegacyDialect로 확인했다. Windows에서 별도 WSL2 환경과 Docker 데몬을 만들고 임시 스키마별로 합성 데이터만 사용했다.

## 빈 스키마에서 시작하기

저장소 루트에서 다음 명령을 실행한다. 호스트의 15489 포트를 이미 사용 중이면 다른 로컬 포트를 지정한다. 아래 컨테이너는 자동 생성한 임시 관리자 암호를 시작 로그에 출력하므로 로그를 공유하지 않는다.

```powershell
docker run -d --name outven-xe-check -p 127.0.0.1:15489:1521 -e ORACLE_RANDOM_PASSWORD=yes gvenzl/oracle-xe:18.4.0-slim@sha256:118d22f6df24caff2456323e334c14b9cfcc8fad7475b5421fa1638baa6f54ca
docker exec outven-xe-check healthcheck.sh
```

상태 확인 명령이 종료 코드 0을 반환하면 이 이미지의 `createAppUser` 명령으로 임시 사용자를 만든다. 영문과 숫자로 만든 테스트용 암호를 지정하고 SQL*Plus 로그인 프롬프트에도 같은 값을 입력한다.

```powershell
$env:SPRING_DATASOURCE_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Temporary Oracle password' -AsSecureString)).Password
docker exec outven-xe-check createAppUser OUTVEN_CHECK $env:SPRING_DATASOURCE_PASSWORD XEPDB1
docker cp oracle_ddl_OutvenDB.sql outven-xe-check:/tmp/outven-fresh.sql
docker exec -it outven-xe-check sqlplus -L outven_check@XEPDB1
```

```sql
@/tmp/outven-fresh.sql
SELECT COUNT(*) FROM user_tables;
SELECT COUNT(*) FROM board;
EXIT
```

새 DDL의 결과는 테이블 15개와 게시글 0건이다. 객체가 있는 스키마에서 설치 스크립트를 실행하면 첫 DDL 전에 중단한다.

## 앱 및 테스트

일반 기동에 필요한 메일·로그인·데이터소스 설정은 [실행 설정](runtime-configuration.md)을 따른다. WAR에 `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`를 지정해 빈 Oracle 스키마로 기동했다. 같은 DB로 기본 프로필, `demo`, `demo` 순서로 세 번 실행했을 때 게시글은 각각 0건, 10건, 10건이었다. 세 번 모두 `GET /`와 `GET /loginForm`이 HTTP 200을 반환했다.

Oracle 회귀 테스트는 독립된 일회용 스키마에서 실행한다. 게시판 테스트는 자체 픽스처를 쓰고, 계정 테스트는 메일 발송기를 테스트 대역으로 바꾸며 합성 계정을 남긴다. 새 PowerShell 세션에서 아래와 같이 설정한다.

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:oracle:thin:@//127.0.0.1:15489/XEPDB1'
$env:SPRING_DATASOURCE_USERNAME = 'OUTVEN_CHECK'
$env:SPRING_DATASOURCE_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Temporary Oracle password' -AsSecureString)).Password
$env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'oracle.jdbc.OracleDriver'
$env:SPRING_JPA_PROPERTIES_HIBERNATE_DIALECT = 'org.hibernate.community.dialect.OracleLegacyDialect'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'validate'
$env:OUTVEN_ACCOUNT_TEST_URL = $env:SPRING_DATASOURCE_URL
Set-Location outven
.\gradlew.bat test --rerun-tasks --tests '*BoardPersistenceTest' --tests '*BoardRegressionTest' --tests '*HomeBoardQueryTest' --tests '*AccountFlowTests'
```

Oracle에서 `BoardPersistenceTest` 1건, `BoardRegressionTest` 3건, `HomeBoardQueryTest` 1건, `AccountFlowTests` 9건이 통과했다. 게시글·댓글·댓글 추천의 생성 키와 CRUD, 홈과 상세 링크, 게시판 범위의 검색·페이지 집계, 댓글 추천 동시성을 확인했다. 계정 테스트에서는 가입과 메일 확인, 재설정 코드의 계정 귀속·만료·동시 소비, 탈퇴와 재가입 경합에서의 ID 보존도 확인했다. 끝나면 PowerShell 세션을 닫고 이 예시에서 만든 임시 컨테이너와 볼륨을 `docker rm -fv outven-xe-check`로 정리한다.

## 홈 조회 측정값

같은 JVM과 Oracle 세션에서 합성 게시글 500건을 사용했다. 한 번의 측정에서 추천 글 8건과 5개 카테고리의 글을 읽었다. 기존 `Page` 경로와 화면에 필요한 목록만 읽는 경로는 같은 순서의 게시글 ID 52개를 반환했다. 10쌍을 워밍업한 뒤 실행 순서를 교대하며 40쌍을 측정했고, 매 조회 전에 영속성 컨텍스트를 비웠다.

| 6개 패널을 조회하는 1회 호출 | 기존 | 변경 후 |
| --- | ---: | ---: |
| Hibernate가 준비한 SQL | 12 | 6 |
| 조회 구간 p50 | 17.701 ms | 13.394 ms |
| 조회 구간 p95 | 30.092 ms | 24.982 ms |

시간은 Java에서 측정한 데이터 조회 구간에만 해당한다. HTTP 렌더링, 브라우저와 운영 트래픽은 측정 범위 밖이다. 실행별 원자료(마이크로초), SQL 개수, 워밍업과 표본 수는 Gradle의 `build/test-results/test/TEST-com.example.outven.HomeBoardQueryTest.xml`에 출력된다.

## 기존 데이터가 있는 경우

빈 스키마용 DDL을 기존 DB에 적용하지 않는다. 백업한 복제본에서 실제 테이블·컬럼명, 생성 키, 트리거, 제약과 데이터 상태를 확인하고 애플리케이션 및 다른 쓰기 작업을 중단한 상태에서 해당 변경만 적용한다. Oracle DDL은 암시적으로 커밋된다.

1. [댓글 추천 정합성](../db/migrations/02_comment_recommendations.sql)은 두 가지 과거 테이블·컬럼 표기를 인식한다. 중복 추천, 참조할 댓글이 없는 추천, 집계와 실데이터 차이가 있으면 변경 전에 중단된다.
2. [게시판 ID 생성](../db/migrations/03_board_generated_ids.sql)은 누락된 게시글 시퀀스를 기존 최댓값 위에 만들고, 댓글·추천의 일반 숫자 PK에는 시퀀스 기본값을 추가한다. 기존 IDENTITY와 기본값은 보존한다. 사용자 정의 INSERT 트리거와 기존 시퀀스가 실제 데이터보다 뒤처진 경우는 직접 점검해야 한다.
3. [비밀번호 재설정](../db/migrations/20261204_password_reset.sql)은 회원별 일회용 재설정 기록 테이블을 만든다. [회원 ID 예약](../db/migrations/04_retired_member_ids.sql)은 사용한 ID의 해시를 보존한다.

두 가지 과거 스키마 형태를 검사했다.

- 현재 ORM 구조에 과거 댓글 컬럼 이름과 일반 숫자 PK를 재현한 스키마에서 02와 03을 각각 두 번 실행했다. 기존 게시글·댓글·추천 ID 80·90·100을 보존했고 이후 Hibernate의 신규 ID 생성과 CRUD가 통과했다. 04를 재실행한 후 활성 계정 하나와 사용 이력이 남은 ID 두 개의 해시가 유지됐다.
- 커밋 `40e6396`에 있던 13개 테이블의 DDL을 별도 스키마에 설치했다. 활성 회원과 과거 회원 흔적을 넣고 02, 03, 비밀번호 재설정, 04 순서로 실행했다. 04를 두 번 실행한 후 기존 `SKINCOMMENT`, `CHAMPIONRATE`, `CHAMPSKINRATE`, `BOARDREPORT`, 댓글 추천 및 회원의 ID 해시 6개가 모두 일치했다. 기존 계정과 게시판의 세 PK도 유지됐다.

두 번째 검증의 범위는 마이그레이션과 데이터 보존이다. 초기 덤프에는 회원의 `NICKNAME`·`USERROLE`, `BLACKLIST` 누락 등 현재 ORM과 다른 구조가 있다. 이 덤프나 운영 스키마 전체에서 앱을 기동하려면 실제 구조와 매핑을 별도로 대조해야 한다.

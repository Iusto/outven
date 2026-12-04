# Outven 실행 설정

WAR를 실행하는 Tomcat 서비스나 Java 프로세스에 다음 환경 변수를 전달한다. 인증 정보는 실행 계정이 읽을 수 있는 보호된 환경 설정이나 비밀 저장소에서 주입한다. 같은 항목에 Spring Boot의 외부 설정 파일을 사용할 수도 있다.

| 환경 변수 | 용도 |
|---|---|
| `OUTVEN_DB_URL` | Oracle JDBC Thin URL. 예를 들어 로컬 테스트 서비스는 `jdbc:oracle:thin:@//127.0.0.1:1521/XEPDB1` |
| `OUTVEN_DB_USERNAME`, `OUTVEN_DB_PASSWORD` | 해당 환경의 DB 계정과 비밀번호 |
| `OUTVEN_REMEMBER_ME_KEY` | 배포 환경별로 생성한 무작위 서명 키. 32바이트 이상을 공급하고 같은 환경의 인스턴스와 재시작 간에 유지한다. 교체하면 기존 remember-me 쿠키가 무효가 된다. |
| `OUTVEN_SMTP_HOST`, `OUTVEN_SMTP_PORT` | SMTP 서버. 포트 기본값은 587 |
| `OUTVEN_SMTP_USERNAME`, `OUTVEN_SMTP_PASSWORD` | SMTP 인증 계정과 비밀번호. SMTP 인증의 기본값은 활성이다. |
| `OUTVEN_REDIS_HOST`, `OUTVEN_REDIS_PORT`, `OUTVEN_REDIS_PASSWORD` | Redis 호스트·포트·선택적 비밀번호. 기본 연결 주소는 `localhost:6379` |

격리된 테스트용 SMTP 수신기를 쓰면 `OUTVEN_SMTP_HOST=127.0.0.1`과 수신기 포트를 지정한다. 수신기가 인증과 STARTTLS를 제공하지 않을 때에만 `OUTVEN_SMTP_AUTH=false`, `OUTVEN_SMTP_STARTTLS_REQUIRED=false`로 실행한다. 기본 설정에서는 SMTP 인증과 STARTTLS가 필요하다.

SQL*Plus용 `admin.sql`은 스키마 계정을 만든 뒤 `PASSWORD` 명령의 숨김 프롬프트에서 새 비밀번호를 입력받는다. 단독 JDBC 점검 프로그램 `OracleConnectionTest`도 같은 `OUTVEN_DB_*` 환경 변수를 사용한다.

게시판 첨부 이미지는 기본적으로 실행 디렉터리의 `static/storage`에 보관한다. 외장 Tomcat에서는 서비스 계정이 읽고 쓸 수 있는 영구 디렉터리를 Spring 설정 `outven.storage-directory`로 지정할 수 있다. 이전에 올린 이미지도 같은 디렉터리에 두면 기존 게시글 URL로 조회할 수 있다.

## 이전 공개본의 자격증명 처리

이전 Git 커밋과 과거에 내려받은 사본에는 고정 DB·메일 설정과 remember-me 키가 들어 있다. 실제로 사용한 값은 각 발급처에서 교체하고 배포 설정을 갱신해야 한다. 메일 비밀번호나 앱 비밀번호는 이전 값을 폐기한다. 현재 `before.zip`에는 환경 변수로 바꾼 당시 소스와 리소스를 보관하고, 이전 값을 포함한 메일 클래스의 컴파일 결과는 제외했다.

# Outven

Outven はゲーム掲示板、コメントと投票、会員管理、チャンピオンとスキンの情報を扱う Spring MVC アプリケーションです。2024 年 2 月、非情報系出身者を中心とする 4 人の教育プロジェクトとして始めました。チーム開発の終了後、約 1 か月かけて個人でリファクタリングを行い、2025 年 5 月には人気投稿の取得に Redis キャッシュを導入しました。[한국어 문서](README.md)

## 掲示板のリファクタリング

チーム開発時には各掲示板に専用のコントローラと Mustache テンプレートがありました。リファクタリング後は、自由・攻略・パッチ情報など 9 種類の掲示板を共通の `BoardController` でカテゴリーに対応付けています。一覧と検索の処理を共有し、画像掲示板には専用ビューを残しました。ヘッダー、ナビゲーション、フッターは Thymeleaf Fragment で共通化しました。[掲示板コントローラ](outven/src/main/java/com/example/outven/controller/BoardController.java) · [共通レイアウト](outven/src/main/resources/templates/layouts)

| ソースファイルの比較 | チーム開発版 | 個人リファクタリング後の公開版 |
|---|---:|---:|
| `controller` パッケージ直下の Java ファイル | 15 | 11 |
| `templates/` 以下のテンプレート | Mustache 104 | HTML 35 |

チーム開発版と公開コミット `9f899ac` の同じソースディレクトリを比較しました。テンプレートには共通フラグメントを含め、ビルド時のコピーを除いています。[リファクタリング後の公開版](https://github.com/Iusto/outven/tree/9f899acb99d247f9fb8231eb305441337e4d9a5b)

## 実装

- **投稿の取得** — 一覧はカテゴリー単位でページングし、詳細画面ではコメントを別にページングします。人気投稿は Redis から取得し、キャッシュミス時には閲覧数上位 10 件を DB から読み出して 30 秒間保存します。[掲示板サービス](outven/src/main/java/com/example/outven/service/BoardService.java) · [投稿リポジトリ](outven/src/main/java/com/example/outven/repository/BoardRepository.java)
- **会員と管理者** — 登録時にメールアドレスを確認し、パスワードは BCrypt ハッシュで保存します。パスワード再設定コードは対象の会員だけが一度だけ使えます。パスワード再設定、管理者権限の変更、アカウントの停止は既存のログインセッションにも反映されます。管理機能と投稿の作成・編集はログイン中の会員の権限に基づいて判定します。[セキュリティ設定](outven/src/main/java/com/example/outven/service/security/SecurityConfig.java) · [会員機能の回帰テスト](outven/src/test/java/com/example/outven/AccountFlowTests.java) · [権限の回帰テスト](outven/src/test/java/com/example/outven/SecurityFlowTests.java)
- **ファイルとエラーレスポンス** — 投稿の作成・更新に伴うファイルの保存は `FileService` が担当します。共通の `@ControllerAdvice` は不正な引数とサーバー例外を HTTP 400・500 に変換します。[ファイルサービス](outven/src/main/java/com/example/outven/service/FileService.java) · [例外処理](outven/src/main/java/com/example/outven/exception/GlobalExceptionHandler.java)

## ビルドと実行

Java 17、Spring Boot 4.0.10、Spring Data JPA/Hibernate、Oracle 18c XE、Redis、Thymeleaf、Bootstrap を使用します。Gradle Wrapper 8.14.8 でテストと WAR のパッケージングを行います。リポジトリのルートから実行してください。

```powershell
cd outven
.\gradlew.bat clean build
```

Linux・macOS では同じディレクトリで `./gradlew clean build` を実行します。成果物は `outven/build/libs/` に出力されます。通常の WAR は Tomcat 11 など Servlet 6.1 以上の外部コンテナに配置でき、実行可能 WAR は `java -jar` で起動できます。コンテキストテスト・機能テストには専用のテストプロファイルを使います。実際に起動する前にデータベースのスキーマと実行環境の設定が必要です。[ビルド設定](outven/build.gradle) · [実行環境の設定](docs/runtime-configuration.md)

Outven は現在運用していないポートフォリオ作品です。Spring Boot を 3.2.2 から 4.0.10 に更新しました。4.0.10 は、次の二つのセキュリティ勧告で 4.0 系の公開修正版に指定されています。[CVE-2026-59414](https://spring.io/security/cve-2026-59414/) · [CVE-2026-59411](https://spring.io/security/cve-2026-59411/)

| 検証環境 | 確認した内容 |
|---|---|
| Java 17 · H2 | `clean build` で回帰テスト 26 件が通過しました。GitHub Actions でもプルリクエストとプッシュのたびに同じビルドで WAR を生成します。[ビルドワークフロー](.github/workflows/build.yml) |
| 検証用の Oracle 18c XE | 会員機能 9 件、掲示板・一覧取得 5 件の計 14 件が通過しました。デフォルト → `demo` → `demo` の順に起動すると、投稿数は 0 → 10 → 10 件でした。[Oracle の検証記録](docs/ORACLE-VERIFICATION.md) |
| 外部 Tomcat 11.0.29 · ローカル SMTP | 通常の WAR と実行可能 WAR の両方で会員登録とパスワード再設定を確認しました。Chrome では `/outven` から画像付きの投稿を作成し、ダウンロードした画像が元のファイルと一致することも確認しました。 |

## Oracle での検証とトップページの一覧取得

ローカルの Oracle 18c XE 18.4 の空スキーマに DDL を適用し、テーブルを作成しました。Hibernate のマッピング検証を通過し、投稿・コメント・投票の保存、取得、削除を確認しました。[Oracle の検証記録と再現手順](docs/ORACLE-VERIFICATION.md)

トップページの 6 つの一覧では総ページ数を表示しないため、各一覧の総件数を数えるクエリを省きました。同じ Oracle 環境にテスト用の投稿を 500 件用意し、新旧両方式を 10 組ウォームアップしてから 40 組を交互に計測しました。どちらも同じ 52 件を同じ順序で返しました。表の時間は、6 つの一覧を DB から取得する区間の値です。[クエリ変更と H2 での比較](docs/home-board-queries.md)

| トップページの一覧取得 | 変更前 | 変更後 |
|---|---:|---:|
| SQL 実行回数 | 12 回 | 6 回 |
| 取得時間の中央値 | 17.701 ms | 13.394 ms |
| 取得時間の 95 パーセンタイル | 30.092 ms | 24.982 ms |

## 構成図とデータベース

以下はチーム開発と個人リファクタリング当時の設計資料です。新しいテスト環境では、リポジトリの DDL とマイグレーションを参照してください。[Oracle のテーブル定義](oracle_ddl_OutvenDB.sql) · [スキーマ変更履歴](db/migrations)

![Outven アーキテクチャ](docs/architecture.png)

![Outven ERD](docs/erd.png)

## 振り返り

最初はチームでバックエンド開発と MVC の構成を学ぶことに集中しました。その後、複数の掲示板で同じ修正を繰り返す中で、画面と検索条件をどこまで共有できるかを検討し、認証とファイル処理の責務をコントローラから切り離しました。約 1 か月の個人リファクタリングをやり遂げたことで、一人でも Web プロジェクトを最後まで進められるという自信がつきました。この経験は、後続プロジェクト「별 헤는 밤（星を数える夜）」の構造設計と認証機能にも生きています。

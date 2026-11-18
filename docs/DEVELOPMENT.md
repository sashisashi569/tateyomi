# 開発

縦読みのビルド・テスト・検証の手順。製品仕様は [README.md](../README.md)、
モジュール構成とデータ保存は [ARCHITECTURE.md](ARCHITECTURE.md) を参照。

## devshell

Nix flake の devshell に JDK 17、Gradle、Android SDK 35、build-tools 35、
エミュレータと system image（android-35 default x86_64）を含めています。
`local.properties` は不要です。

```bash
nix develop

gradle assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
gradle testDebugUnitTest    # JVM ユニットテスト
gradle lintDebug
gradle assembleRelease      # 署名なし release APK（R8 有効）
```

`direnv` を使う場合は `.envrc` の `use flake` を許可してください。

## 端末へのインストール

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## エミュレータでの確認

画面の動作確認はエミュレータで行います（実機は手動確認）。
AVD の作成、ヘッドレス起動、`uiautomator dump` による画面確認手順は
[AGENTS.md](../AGENTS.md) の「動作確認の分担」を参照してください。

## JVM ユニットテスト

```bash
gradle testDebugUnitTest
```

- `ReaderLayoutTest`：字数・行数・禁則・ルビ分割・ページ/進捗の往復
- `ReaderMetricsTest`：行数・行間を保った自動縮小、行ピッチ、余白の比例スケーリング
- `VerticalGlyphsTest`：省略記号・ダッシュ類の縦組み回転判定
- `FontsTest`：端末フォントIDの解決、追加フォントの解決・フォールバック
- `FontMetadataTest`：フォントでないファイルの書体名解析
- `AppearanceTest`：カラーテーマ／AMOLED の既定値・保存形式
- `SpreadTest`：自動／単ページ／見開きの判定、ページペアと端数ページ
- `BackupTest`：プリセットの同名マージ、読書進捗の照合・新しい方の採用、統計の単調マージ、JSON往復
- `SettingsTest`：余白範囲・ルビサイズ係数・表紙スキップ既定値、フォルダごとの並び替え保存
- `EpubParserTest`：合成 EPUB（ルビ、画像、SVG挿絵、外字インライン画像、名前空間付き OPF、固定レイアウト画像 spine）
- `XhtmlParserTest`：青空文庫風XHTMLのメタデータ・ルビ、画像入りZIP
- `ComicArchiveParserTest`：CBZのページ順・ComicInfo・表紙、数字を含む自然順
- `KindleParserTest`：合成MOBI7の本文・メタデータ・画像、合成KF8の本文再構成
- `LibraryModelTest`：フォルダ・タグ・JSON往復、同一書籍判定、並び替え（読了を最後に・ランダム・表示リスト）
- `ArchiveExtractorTest`：ZIP / 7z の一括展開、画像アーカイブ判定、ZIP Slip 拒否
- `FormattingTest`：時間・文字数・連続読書日数
- `LargeImportTest`：画像を多く含む大きな EPUB をディスクへ逐次展開する回帰テスト

## コーパステスト（任意）

手元の EPUB / Kindle / 漫画アーカイブのコーパスを一括パースするテストです。
環境変数があるときだけ実行されます。コーパスはリポジトリに含みません。

```bash
TATEYOMI_EPUB_DIR=~/epub-collection gradle testDebugUnitTest --tests '*EpubCollectionTest*'
TATEYOMI_KINDLE_DIR=~/kindle-samples gradle testDebugUnitTest --tests '*KindleCollectionTest*'
TATEYOMI_COMIC_DIR=~/comic-samples gradle testDebugUnitTest --tests '*ComicCollectionTest*'
TATEYOMI_LARGE_EPUB=~/large-test.epub gradle testDebugUnitTest --tests '*LargeImportTest*'
```

## 計測用シード（任意）

エミュレータで UI を確認するための instrumentation テストがあります。
`app/src/androidTest/assets` のパブリックドメイン EPUB を本棚へ取り込みます。

```bash
gradle connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.tateyomi.SeedLibraryTest
```

`connectedDebugAndroidTest` は終了後にアプリをアンインストールする場合が
あります。その場合は上記 APK を手動インストールし、`adb shell am instrument`
で `SeedLibraryTest` を実行するとデータが残ります。出典と注意は
`app/src/androidTest/assets/NOTICE.txt` を参照してください。

## バージョンとリリース

`versionName` は `gradle.properties` の `tateyomi.versionName` だけが定義場所で、
`versionCode` は `app/build.gradle.kts` で自動計算します。規則の詳細は
[VERSIONING.md](../VERSIONING.md) を参照してください。更新は
`./scripts/bump-version.sh pre|release|fix|feature|major` で行えます。

リリース APK はローカルの debug keystore でテスト署名して `dist/` に置きます。
`dist/*.apk` は Git 管理外です。バージョンとインストール方法は
`dist/README.txt`（追跡対象）を更新します。

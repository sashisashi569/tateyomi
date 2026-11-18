# アーキテクチャ

縦読みのモジュール構成とデータの保存場所。コマンドやテスト手順は
[DEVELOPMENT.md](DEVELOPMENT.md) を参照。

## モジュール構成

```
app/src/main/java/app/tateyomi/
├── data/
│   ├── EpubParser.kt       EPUB 2/3 のテキスト・ルビ・画像・目次抽出
│   ├── XhtmlParser.kt      XHTML / HTML と HTML入りZIPの抽出
│   ├── ComicArchiveParser.kt  CBZ / CBR / ZIP / RAR の画像ページ抽出
│   ├── KindleParser.kt     MOBI / PRC / AZW / AZW3（PalmDOC・HUFF-CDIC・KF8）
│   ├── ArchiveExtractor.kt ZIP / RAR / 7z の一括展開
│   ├── AppRepository.kt    取り込み、JSON 永続化、フォルダ・タグ・進捗・設定・統計
│   ├── CoverGenerator.kt   表紙の正規化とプレースホルダー生成
│   ├── Fonts.kt            フォント定義（端末フォント・追加フォント・有効ID）
│   ├── FontMetadata.kt     OpenType/TrueType の name テーブルから書体名を取得
│   ├── Model.kt            書籍・フォルダ・章・ブロック・目次・進捗
│   ├── Settings.kt         組式設定とプリセット
│   └── Stats.kt            読書統計
├── reader/
│   ├── ReaderLayout.kt     字数×行数のグリッド組版、禁則処理、ページ割付
│   ├── Spread.kt           見開きのページペアとページャー項目数の計算
│   ├── ReaderFonts.kt      フォントIDから端末ファミリ／フォントファイルを解決
│   ├── ReaderTypefaces.kt  端末フォント・追加フォントの Typeface キャッシュ
│   └── ...
├── ui/
│   ├── MainViewModel.kt    画面状態、読書セッション、本棚操作、進捗保存、フォント管理
│   ├── AppRoot.kt          画面遷移、Snackbar、ライフサイクル
│   ├── library/            本棚
│   ├── reader/             Pager、Canvas 描画、目次・設定シート
│   ├── settings/           設定、表示設定、フォントマネージャー、アプリ情報
│   ├── stats/              読書統計
│   └── theme/              Material 3 テーマ、ライト／ダーク／AMOLED、紙面パレット
└── util/                  時間・文字数・連続読書日数の整形
```

- **組版エンジン**は Android API に依存しない純 Kotlin です。1文字=1セルを
  基本に、ASCII はまとめて回転描画し、ルビは基底文字に追従させます。
  禁則（行頭の句読点・閉じ括弧、行末の開き括弧、欧文単語の空白折り返し）を
  簡易実装しています。
- **行間**は `fontSize × lineSpacing` を行ピッチとして厳密に適用します。
  文字サイズは「字数（インライン方向）」「行数 × 行間（ブロック方向）」の
  両方が端末の表示領域に収まるよう自動縮小され、テキストブロックは
  ページ内で中央寄せになります。行数は指定どおりに保たれます。
- **進捗**は `chapterIndex` と `chapterFraction` で保存するため、字数・行数・
  組方向を変えても同じ章内位置へ戻れます。
- **目次**は EPUB の fragment（`#id`）をブロックへ対応付け、章頭ではなく
  実際の見出し位置へジャンプします。Gutenberg の目次に混ざるルビ読みを
  見出し本文で補正します。
- **設定**はシートを閉じたときに適用します。スライダー操作中にページ割付が
  再計算されてシートが揺れるのを避けるためです。
- **表示設定の編集UI**は `ui/components/ReaderSettingsContent.kt` に集約し、
  リーダーの「表示」シートと設定画面の「表示設定」で共有しています。設定画面
  では変更を即時保存し、リーダーのシートでは閉じたときにまとめて適用します。

## 保存先

アプリ専用領域 `filesDir/tateyomi/` 以下です。書き込みは `AppRepository` が
唯一の窓口です。

```
library.json                  本棚インデックス（フォルダ・タグ・形式を含む）
settings.json                 組式設定・プリセット・フォント一覧・フォルダごとの並び替え
stats.json                    読書統計
fonts/<uuid>.<ttf|otf|ttc>    追加したフォント
books/<uuid>/source.<ext>     取り込んだ原本（epub / xhtml / cbz / cbr / mobi / azw3 など）
books/<uuid>/content.json     抽出済み本文（章・ブロック・ルビ・アンカー）
books/<uuid>/cover.jpg        正規化した表紙
books/<uuid>/images/<hash>    本文画像
```

開発版（0.0.x）の間は後方互換を持ちません。`settings.json` の項目名や形式を
変えた場合、旧設定は読み込まずに既定値から始まります。

本は取り込み時にアプリ領域へコピーします。元ファイルを移動・削除しても
読めます。本を削除すると上記ディレクトリと統計からも削除します。長押しメニューの
「書き出す」は取り込んだ原本をそのまま書き出します。
追加フォントもアプリ領域へコピーするため、元ファイルを削除しても使用できます。
フォントファイルが見つからない場合は一覧から除外し、使用中なら明朝へ戻します。

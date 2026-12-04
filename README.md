# OPChat
[![Paper 1.21.11](https://img.shields.io/badge/Paper-1.21.11-brightgreen.svg)](https://fill-ui.papermc.io/projects/paper/version/1.21.11)
[![GitHub release](https://img.shields.io/github/release/gorogoro-space/OPChat.svg)](https://github.com/gorogoro-space/OPChat/releases)
[![contributions welcome](https://img.shields.io/badge/contributions-welcome-brightgreen.svg?style=flat)](https://github.com/gorogoro-space/OPChat/issues)
[![License: GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue.svg)](https://github.com/gorogoro-space/OPChat/blob/main/LICENSE)

Operator chat system.

OP(オペレーター)どうしだけで会話できるチャットと、OP から全員へメッセージを流すコマンドを追加するプラグインです。

# Requirements
- Paper 1.21.11
- Java 21

# Installation method
Please place the .jar file in the Paper plugins folder.

.jar ファイルを Paper の plugins フォルダに置き、サーバーを再起動してください。

# Usage
```
/o <message>     OP 全員にだけメッセージを送ります
/url <message>   OP が全員にメッセージ(URL など)を送ります
/opoff           自分の OP 権限を一時的に外します(配信時など)
/opon            /opoff で外した自分の OP 権限を戻します
```
- `/o`・`/url`・`/opoff` は OP だけが使えます。OP 以外が実行しても何も起きません
- `/o` のメッセージは `[OP] 名前: メッセージ` の形で、オンラインの OP 全員に届きます
- `/url` のメッセージは `名前: メッセージ` の形で、オンラインの全員に届きます
- `/opoff` を実行すると、自分の OP 権限が外れます。配信が終わったら `/opon` で自分で OP に戻せます
  - `/opon` を使えるのは、`/opoff` で自分の OP を外した人だけです。ほかの人が実行しても何も起きません
  - OP を外している間は、ログインのたびに「OP権限がOFFです。(/opon で戻せます。残り N 日)」と表示します
  - `/opon` で戻せるのは、OP を外してから `opon-expire-days` 日(既定は 31 日)の間だけです。期限が切れると OP に戻せなくなるので、管理者に OP に戻してもらってください
  - 戻したときの OP レベルは、server.properties の `op-permission-level` になります
  - 誰が OP を外したか・戻したかは、サーバーのログに出ます

# Configuration
`plugins/OPChat/config.yml`(初回の起動時に作られます。変更したらサーバーを再起動してください)。1 以上の整数でない場合は、警告をログに出して 31 日として扱います
```yaml
# /opoff で OP を外してから、/opon で戻せる日数(1 以上の整数)
# 変更したらサーバーを再起動してください
opon-expire-days: 31
```

# Data
`plugins/OPChat/config.yml` の `opoff-players` に、`/opoff` で OP を外したプレイヤーの UUID と、外した日時を保存します。書き込みは専用スレッドで行います。

以前のバージョンの `/opchatoff` で使っていた `off-players` / `notified-players` は、起動時に自動で消します。

# Disclaimer
Do not assume any responsibility by use. Please use it at your own risk.

## ビルド

JDK 21 が必要です。Gradle はラッパー(`gradlew`)が自動でダウンロードするので、別途インストールする必要はありません。

```
gradlew.bat clean build
```

(macOS / Linux では `./gradlew clean build`)

## IntelliJ IDEA でのビルド手順

本プロジェクトはビルドツールに Gradle を使用しています。
IntelliJ IDEA 上で正しくプラグイン（JARファイル）を生成するには、以下の手順を実行してください。
「ビルド → アーティファクトのビルド」はクラスファイルが入らないことがあるので使わないでください。

### 🛠️ ビルド手順

1. IntelliJ IDEA の画面右端にある **「Gradle」タブ** をクリックして開きます。
2. プロジェクト名（OPChat）を展開し、 **`Tasks`** ツリーを開きます。
3. リスト内にある **`clean`** をダブルクリックして実行します（古いビルドキャッシュを削除します）。
4. 続けてリスト内にある **`build`** をダブルクリックして実行します。

### 📦 生成されたファイルの場所
ビルドが成功すると、プロジェクトのルート直下に `build/libs` フォルダが作成（または更新）され、その中に中身の詰まった正しい JAR ファイルが生成されます。

* **生成先:** `build/libs/OPChat-<version>.jar`(例: `OPChat-1.1.jar`。バージョンは `gradle.properties` の `version`)

この JAR ファイルを Minecraft サーバーの `plugins` フォルダに配置してください。

## 開発(IntelliJ IDEA で Claude Code を使う)

このリポジトリには、AI コーディングツール [Claude Code](https://docs.claude.com/ja/docs/claude-code/overview) 向けの作業ルールを書いた `CLAUDE.md` があります。IntelliJ IDEA で使う手順は次のとおりです。

1. Claude の有料プラン(Pro / Max)か、Anthropic API のアカウントを用意します。
2. Windows では、先に [Git for Windows](https://git-scm.com/downloads/win) をインストールします。
3. Claude Code 本体をインストールします。Windows では PowerShell で次を実行します。
   ```
   irm https://claude.ai/install.ps1 | iex
   ```
4. IntelliJ IDEA の「設定 → プラグイン → Marketplace」で「Claude Code」を検索してインストールし、IDE を再起動します。検索結果には Anthropic 以外が作った似た名前のプラグインも表示されます。プラグイン名の下に書かれた提供元が「Anthropic」になっているものを選んでください。
5. プロジェクトを開いて、ターミナルで `claude` を実行します(`Ctrl+Esc` でも起動できます)。初回はブラウザでログインします。

起動すると `CLAUDE.md` が自動で読み込まれ、このプロジェクトの設計方針に沿って作業します。

## ライセンス

[LICENSE](LICENSE) を参照してください。

## kubotan へのメモ

リポジトリを新規作成したら、**必ず Watch を設定すること**(忘れない!)。
GitHub の自動 Watch 機能は 2025 年 5 月に廃止されたため、設定しないと他の人が立てた issue や PR の通知が届かない。

1. リポジトリのページ右上の **「Watch」** を押す
2. **「Custom」** を選び、**Issues**、**Pull requests**、**Security alerts** にチェックを入れる

あわせて、リポジトリの **Settings → Advanced Security** で次の項目を ON にすること。

- **Private vulnerability reporting**: 脆弱性を非公開で報告してもらえるようにする
- **CodeQL analysis**: 「Set up」から **Default** を選び、コードの脆弱性を自動で検査する
- **Secret Protection**(Secret scanning)と **Push protection**: トークンなどの秘密情報がコミットに含まれていないか検査し、含まれる push を止める
- **Dependabot alerts**: 依存ライブラリの既知の脆弱性を知らせる(自作のリポジトリと、独自の変更を入れたフォークだけ。変更のないフォークは OFF のまま)

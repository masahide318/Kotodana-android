# Kotodana for Android

Mac 版 [Kotodana](https://github.com/) の最小構成を Android 向けに移植した、自分用のクリップボード履歴＆スニペットシェルフアプリです（Kotlin + Jetpack Compose）。

## 主な機能

- **クリップボード履歴の自動記録**
  - コピーしたテキストを自動で履歴に保存（重複は先頭移動、上限 300 件、パスワード等の機密コピーは除外）
- **いつでも呼べるオーバーレイシェルフ**
  - 画面端の半透明ハンドル（タップで表示／上下ドラッグで位置調整）またはクイック設定タイルから、他アプリの上にシェルフを表示
  - カードタップで元のアプリの入力欄へ自動貼り付け（入力欄がない場合はクリップボードへコピー）
  - コピーアイコンでコピーのみ、しおりアイコンで履歴をスニペット化
  - 履歴・スニペット横断検索（全角半角・大文字小文字を区別しない複数語 AND 検索）
- **スニペット管理**
  - フォルダの作成・編集・削除・色分け
  - スニペットの作成・編集・削除・検索・コピー

## ビルドと実機インストール（Pixel 等）

```sh
# テスト実行
JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-21.jdk/Contents/Home ./gradlew testDebugUnitTest

# デバッグ APK ビルド
JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-21.jdk/Contents/Home ./gradlew assembleDebug

# USB 接続した端末へビルド・インストール・クリップボード監視権限付与を一括実行
./scripts/install-and-setup.sh
```

## 初回セットアップ（端末側）

1. アプリを開き、「設定」タブから以下を許可します。
   - **他のアプリの上に表示**（シェルフと画面端ハンドル用）
   - **ユーザー補助（Kotodana 自動貼り付け）**（タップで入力欄へ自動貼り付けするため）
   - **通知**（常駐サービス用）
   - **バッテリー最適化を除外**（バックグラウンド監視を止めないため）
2. バックグラウンドでのクリップボード自動監視を有効にするため、PC から以下を 1 回実行します（`scripts/install-and-setup.sh` に含まれています）。

```sh
adb shell pm grant dev.kotodana.android android.permission.READ_LOGS
```

> APK を直接端末にダウンロードしてインストールした場合、Android の「制限付き設定」でユーザー補助がグレーアウトすることがあります。その場合は **設定 → アプリ → Kotodana → 右上の「⋮」→「制限付き設定を許可」** を選ぶか、`adb install -r` でインストールしてください。

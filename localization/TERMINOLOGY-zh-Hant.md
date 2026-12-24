# Traditional Chinese (Taiwan) terminology

`zh-Hant.json` uses the meanings in the [Simplified Chinese guide](TERMINOLOGY.md),
written in Taiwan characters and wording. It was first converted from `zh-Hans.json`
with OpenCC `s2twp` (Taiwan phrases), then corrected by hand as below. When a
`zh-Hans.json` entry changes, update the matching `zh-Hant.json` entry too; the
generator fails if the keys differ.

## Game terms

| English | Taiwan | Simplified | Note |
| --- | --- | --- | --- |
| boss | 頭目 | 首领 | Taiwan players' usual word; Boss Time Attack is 頭目計時挑戰. |
| tap | 點擊 | 点击 | Keep 點擊 in prompts and narration; OpenCC's 點選 means "select". |
| squishy | 軟萌夥伴 | 软萌伙伴 | |
| Flurry | 疾風連打 | 疾风连打 | Check that the name stays whole: OpenCC split 連打開始 into 連開啟始. |
| the app | App | 应用 | Share App is 分享 App. |
| save (progress) | 儲存 | 保存 | |
| settings | 設定 | 设置 | |
| device | 裝置 | 设备 | |
| data | 資料 | 数据 | |
| menu | 選單 | 菜单 | |
| screen | 螢幕 | 屏幕 | |
| online | 線上 | 在线 | |

The other terms keep their Simplified meaning in Traditional characters, such as
計時挑戰, 捏爆, 連擊, 蒙面 and 合力捏捏.

## Corrections to OpenCC output

OpenCC uses some software terms that read wrongly in a game. These are reverted:
鏡像 (not 映象), 拋出 (not 丟擲), 實例 (not 例項), 循環 (not 迴圈),
發布 (not 釋出) and 權限 (not 許可權).

## Punctuation

Use 「」 and 『』 for quotation marks instead of “” and ‘’. Full-width ，。！？ are unchanged.

A native Taiwan speaker has not reviewed this catalogue yet.

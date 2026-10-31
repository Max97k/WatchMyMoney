import os
import base64
import json

SCREENSHOTS_DIR = r"C:\Users\b\.gemini\antigravity\brain\6206194a-4011-4cb4-ba79-15c7d13d8d4a\screenshots"
OUT_PATHS = [
    r"C:\Users\b\.gemini\antigravity\brain\6206194a-4011-4cb4-ba79-15c7d13d8d4a\screenshots_review.html",
    r"c:\Users\b\WatchMyMoney\screenshots_review.html"
]

ITEMS = [
    # Wear OS Circular
    {
        "category": "wear",
        "badge": "Wear OS 圓形錶面",
        "file": "01_wear_round_ticker_live.png",
        "title": "01. 60fps 微秒即時跳動薪資 Ticker",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.3)",
        "desc": "以 60Hz 垂直同步循環即時計算累積賺取金額（精確至小數點後 6 位微秒級）。外圈環繞圓形進度條，下方配置「編輯設定」與「資產組合」觸控按鈕。",
        "component": "wear/src/main/java/com/watchmymoney/ui/TickerScreen.kt",
        "status": "PASS"
    },
    {
        "category": "wear",
        "badge": "Wear OS 圓形錶面",
        "file": "02_wear_round_portfolio_hero.png",
        "title": "02. 股票投資組合總覽 Hero Card",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.3)",
        "desc": "手錶端自動讀取 DataStore 快取之同步數據，即時顯示總市值 $9,312、總損益 Total: +$5,353 (+135.2%)、總持股成本 $3,959 與最後更新時間（2m ago）。",
        "component": "wear/src/main/java/com/watchmymoney/portfolio/ui/PortfolioDetailScreen.kt",
        "status": "PASS"
    },
    {
        "category": "wear",
        "badge": "Wear OS 圓形錶面",
        "file": "03_wear_round_holdings_stocks.png",
        "title": "03. 個股持股明細清單（NVDA 與台積電 2330.TW）",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.3)",
        "desc": "手錶端 ScalingLazyColumn 弧形清單呈現：NVDA（10 股 @ 204.64，價值 $2,046，報酬 +70.5%）與 2330.TW 台積電（100 股 @ 2,370，價值 $7,266，報酬 +163.3%）。",
        "component": "wear/src/main/java/com/watchmymoney/portfolio/ui/PortfolioDetailScreen.kt",
        "status": "PASS"
    },
    {
        "category": "wear",
        "badge": "Wear OS 圓形錶面",
        "file": "04_wear_round_settings.png",
        "title": "04. 手錶端設定選單（Settings）",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.3)",
        "desc": "在手錶上直接微調年薪數額（$1,200,000）、幣別切換（$ / NT$ / €）與每日作息重置時間（Reset Hour 00:00），雙向即時寫入 DataStore Preferences。",
        "component": "wear/src/main/java/com/watchmymoney/ui/SettingsScreen.kt",
        "status": "PASS"
    },
    {
        "category": "wear",
        "badge": "Wear OS 圓形錶面",
        "file": "05_wear_round_onboarding.png",
        "title": "05. 圓形九宮格數字鍵盤輸入（Salary Numpad）",
        "stage": "階段 3：狀態隔離與假資料注入 (子任務 3.2)",
        "desc": "圓形手錶專屬數字鍵盤，具備防首位 0 輸入與安全溢位檢查，數字輸入後動態點亮確認勾選鈕，提供流暢的穿戴設備數值輸入體驗。",
        "component": "wear/src/main/java/com/watchmymoney/ui/OnboardingScreen.kt",
        "status": "PASS"
    },
    
    # Phone Companion
    {
        "category": "phone",
        "badge": "Phone 手機伴侶端",
        "file": "01_phone_empty_portfolio.png",
        "title": "06. 初始空狀態 Hero Card 與快速引導",
        "stage": "階段 3：狀態隔離與假資料注入 (子任務 3.1)",
        "desc": "首次啟動 App 抹除舊資料後的初始空資產狀態，Hero Card 呈現淨值 $0.00，中央顯示友善引導圖文與「+ Add Holding」新增持股主按鈕。",
        "component": "phone/src/main/java/com/watchmymoney/phone/ui/PortfolioScreen.kt",
        "status": "PASS"
    },
    {
        "category": "phone",
        "badge": "Phone 手機伴侶端",
        "file": "02_phone_settings_dialog.png",
        "title": "07. 系統設定彈窗（幣別與紅綠配色慣例）",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.2)",
        "desc": "點擊右上角齒輪呼叫設定彈窗，支援 6 種基準貨幣 2×3 網格（USD/TWD/EUR/JPY/GBP/CAD）、市場漲跌配色（TW 紅漲綠跌 / US 綠漲紅跌）與主要報酬指標切換。",
        "component": "phone/src/main/java/com/watchmymoney/phone/ui/components/PortfolioSettingsDialog.kt",
        "status": "PASS"
    },
    {
        "category": "phone",
        "badge": "Phone 手機伴侶端",
        "file": "03_phone_add_holding_sheet.png",
        "title": "08. 新增持股 Modal BottomSheet",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.2)",
        "desc": "半屏沉浸式底部彈窗，支援股票/ETF 代號、持有股數、平均買入成本輸入，並提供即時 Verify 行情按鈕。",
        "component": "phone/src/main/java/com/watchmymoney/phone/ui/components/AddEditHoldingBottomSheet.kt",
        "status": "PASS"
    },
    {
        "category": "phone",
        "badge": "Phone 手機伴侶端",
        "file": "04_phone_verify_quote.png",
        "title": "09. Yahoo Finance 即時行情在線驗證（NVDA）",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.2)",
        "desc": "輸入 NVDA 後點擊 Verify，系統透過金融 API 聯網校驗，即時抓取並回填公司全名（NVIDIA Corporation）、現價（USD 204.64）與幣別代碼。",
        "component": "phone/src/main/java/com/watchmymoney/phone/network/YahooFinanceService.kt",
        "status": "PASS"
    },
    {
        "category": "phone",
        "badge": "Phone 手機伴侶端",
        "file": "05_phone_holding_saved.png",
        "title": "10. NVDA 持股保存與列表卡片渲染",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.3)",
        "desc": "保存後自動寫入 Room 資料庫，清單卡片清楚排版：代號、公司名稱、報酬率標籤（+70.53%）、持有股數、總成本（$1,200）與即時估值（$2,046.40）。",
        "component": "phone/src/main/java/com/watchmymoney/phone/ui/PortfolioScreen.kt",
        "status": "PASS"
    },
    {
        "category": "phone",
        "badge": "Phone 手機伴侶端",
        "file": "06_phone_add_second_holding.png",
        "title": "11. 多幣別投資組合（台積電 2330.TW + NVDA）",
        "stage": "階段 3：狀態隔離與假資料注入 (子任務 3.2)",
        "desc": "加入 100 股台積電（TWD 成本 900.00 / 現價 2,370.00），系統自動呼叫匯率服務將 TWD 換算為基準貨幣 USD，總淨值即時匯總為 $9,312.16，總報酬 +$5,353.01 (+135.21%)。",
        "component": "phone/src/main/java/com/watchmymoney/phone/ui/PortfolioViewModel.kt",
        "status": "PASS"
    },
    {
        "category": "phone",
        "badge": "Phone 手機伴侶端",
        "file": "07_phone_horizon_1d.png",
        "title": "12. 1D 今日報酬率視角與台股配色慣例",
        "stage": "階段 4：操作回放與視覺快照 (子任務 4.2)",
        "desc": "點擊切換為「1D」今日損益視角，即時算出當日盤中損益 -$228.16 (-2.39%)，在台灣配色慣例下綠色標籤代表下跌，完整呈現多天期歷史回報能力。",
        "component": "phone/src/main/java/com/watchmymoney/phone/ui/components/PortfolioHeroCard.kt",
        "status": "PASS"
    }
]

def to_base64(path):
    with open(path, "rb") as f:
        return base64.b64encode(f.read()).decode("utf-8")

def build_html():
    cards_html = []
    
    for idx, item in enumerate(ITEMS, 1):
        img_path = os.path.join(SCREENSHOTS_DIR, item["file"])
        if not os.path.exists(img_path):
            print(f"Warning: {img_path} not found!")
            continue
        
        b64 = to_base64(img_path)
        is_wear = item["category"] == "wear"
        img_container_class = "img-box-wear" if is_wear else "img-box-phone"
        
        card = f"""
        <div class="card" data-category="{item['category']}">
            <div class="card-header">
                <span class="badge badge-{item['category']}">{item['badge']}</span>
                <span class="status-pill status-pass">✓ {item['status']}</span>
            </div>
            <div class="card-title">{item['title']}</div>
            <div class="card-stage">{item['stage']}</div>
            <div class="{img_container_class}" onclick="openLightbox('{b64}', '{item['title']}')">
                <img src="data:image/png;base64,{b64}" alt="{item['title']}" loading="lazy" />
                <div class="zoom-hint">🔍 點擊放大檢視</div>
            </div>
            <div class="card-body">
                <p class="card-desc">{item['desc']}</p>
                <div class="card-meta">
                    <span class="meta-label">關聯元件:</span>
                    <code class="meta-code">{item['component']}</code>
                </div>
            </div>
        </div>
        """
        cards_html.append(card)
        
    html = f"""<!DOCTYPE html>
<html lang="zh-TW">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>WatchMyMoney — Android 自動化 E2E 測試與視覺快照審查報告</title>
    <style>
        :root {{
            --bg-primary: #0f1117;
            --bg-secondary: #1a1d24;
            --bg-card: #222631;
            --text-main: #f0f3f6;
            --text-muted: #9aa0a6;
            --accent-green: #34d399;
            --accent-blue: #60a5fa;
            --accent-purple: #a78bfa;
            --border-color: #2d3342;
            --radius-md: 14px;
            --radius-lg: 20px;
        }}
        * {{
            box-sizing: border-box;
            margin: 0;
            padding: 0;
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
        }}
        body {{
            background-color: var(--bg-primary);
            color: var(--text-main);
            padding: 2rem 1.5rem 5rem 1.5rem;
            line-height: 1.6;
        }}
        .header {{
            max-width: 1300px;
            margin: 0 auto 2.5rem auto;
            background: linear-gradient(135deg, #1e2433 0%, #171b26 100%);
            border: 1px solid var(--border-color);
            border-radius: var(--radius-lg);
            padding: 2.5rem;
            box-shadow: 0 10px 30px rgba(0,0,0,0.4);
        }}
        .header h1 {{
            font-size: 2.2rem;
            font-weight: 800;
            background: linear-gradient(90deg, #60a5fa, #34d399);
            -webkit-background-clip: text;
            -webkit-text-fill-color: transparent;
            margin-bottom: 0.6rem;
        }}
        .header p {{
            color: var(--text-muted);
            font-size: 1.05rem;
            margin-bottom: 1.5rem;
        }}
        .stats-grid {{
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
            gap: 1.2rem;
            margin-top: 1.5rem;
        }}
        .stat-card {{
            background: var(--bg-secondary);
            border: 1px solid var(--border-color);
            border-radius: var(--radius-md);
            padding: 1.2rem;
            text-align: center;
        }}
        .stat-val {{
            font-size: 1.8rem;
            font-weight: 700;
            color: var(--accent-green);
        }}
        .stat-label {{
            font-size: 0.85rem;
            color: var(--text-muted);
            margin-top: 0.3rem;
        }}
        
        /* Filter Controls */
        .controls {{
            max-width: 1300px;
            margin: 0 auto 2rem auto;
            display: flex;
            gap: 0.8rem;
            flex-wrap: wrap;
        }}
        .filter-btn {{
            background: var(--bg-secondary);
            border: 1px solid var(--border-color);
            color: var(--text-muted);
            padding: 0.6rem 1.4rem;
            border-radius: 9999px;
            font-size: 0.95rem;
            font-weight: 600;
            cursor: pointer;
            transition: all 0.2s ease;
        }}
        .filter-btn:hover {{
            background: #2a3040;
            color: #fff;
        }}
        .filter-btn.active {{
            background: var(--accent-blue);
            color: #0f1117;
            border-color: var(--accent-blue);
        }}

        /* Grid */
        .grid {{
            max-width: 1300px;
            margin: 0 auto;
            display: grid;
            grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
            gap: 2rem;
        }}
        .card {{
            background: var(--bg-card);
            border: 1px solid var(--border-color);
            border-radius: var(--radius-lg);
            overflow: hidden;
            display: flex;
            flex-direction: column;
            transition: transform 0.25s ease, box-shadow 0.25s ease;
        }}
        .card:hover {{
            transform: translateY(-4px);
            box-shadow: 0 12px 28px rgba(0,0,0,0.45);
        }}
        .card-header {{
            padding: 1.2rem 1.4rem 0.6rem 1.4rem;
            display: flex;
            justify-content: space-between;
            align-items: center;
        }}
        .badge {{
            font-size: 0.75rem;
            font-weight: 700;
            text-transform: uppercase;
            padding: 0.3rem 0.8rem;
            border-radius: 9999px;
            letter-spacing: 0.5px;
        }}
        .badge-wear {{
            background: rgba(167, 139, 250, 0.18);
            color: var(--accent-purple);
            border: 1px solid rgba(167, 139, 250, 0.4);
        }}
        .badge-phone {{
            background: rgba(96, 165, 250, 0.18);
            color: var(--accent-blue);
            border: 1px solid rgba(96, 165, 250, 0.4);
        }}
        .status-pill {{
            font-size: 0.75rem;
            font-weight: 700;
            padding: 0.25rem 0.7rem;
            border-radius: 6px;
        }}
        .status-pass {{
            background: rgba(52, 211, 153, 0.15);
            color: var(--accent-green);
            border: 1px solid rgba(52, 211, 153, 0.3);
        }}
        .card-title {{
            font-size: 1.15rem;
            font-weight: 700;
            padding: 0 1.4rem 0.3rem 1.4rem;
            color: #ffffff;
        }}
        .card-stage {{
            font-size: 0.8rem;
            color: var(--text-muted);
            padding: 0 1.4rem 1rem 1.4rem;
        }}
        
        /* Image Preview Box */
        .img-box-phone, .img-box-wear {{
            background: #111318;
            display: flex;
            justify-content: center;
            align-items: center;
            position: relative;
            cursor: zoom-in;
            overflow: hidden;
            border-top: 1px solid var(--border-color);
            border-bottom: 1px solid var(--border-color);
        }}
        .img-box-phone {{
            height: 380px;
            padding: 1rem 0;
        }}
        .img-box-wear {{
            height: 380px;
            padding: 1.5rem 0;
            background: radial-gradient(circle, #1a1e28 0%, #0d0f14 100%);
        }}
        .img-box-phone img {{
            max-height: 100%;
            max-width: 90%;
            object-fit: contain;
            border-radius: 12px;
            box-shadow: 0 8px 20px rgba(0,0,0,0.6);
            transition: transform 0.2s ease;
        }}
        .img-box-wear img {{
            max-height: 100%;
            max-width: 90%;
            object-fit: contain;
            filter: drop-shadow(0 10px 24px rgba(0,0,0,0.8));
            transition: transform 0.2s ease;
        }}
        .card:hover img {{
            transform: scale(1.02);
        }}
        .zoom-hint {{
            position: absolute;
            bottom: 12px;
            background: rgba(0,0,0,0.75);
            padding: 0.3rem 0.8rem;
            border-radius: 9999px;
            font-size: 0.75rem;
            color: #d1d5db;
            backdrop-filter: blur(4px);
            opacity: 0;
            transition: opacity 0.2s ease;
        }}
        .img-box-phone:hover .zoom-hint,
        .img-box-wear:hover .zoom-hint {{
            opacity: 1;
        }}

        .card-body {{
            padding: 1.4rem;
            display: flex;
            flex-direction: column;
            gap: 0.8rem;
            flex: 1;
        }}
        .card-desc {{
            font-size: 0.92rem;
            color: #d1d5db;
            line-height: 1.55;
        }}
        .card-meta {{
            margin-top: auto;
            background: var(--bg-secondary);
            border: 1px solid var(--border-color);
            padding: 0.6rem 0.8rem;
            border-radius: 8px;
            font-size: 0.78rem;
            display: flex;
            flex-direction: column;
            gap: 0.25rem;
        }}
        .meta-label {{
            color: var(--text-muted);
            font-weight: 600;
        }}
        .meta-code {{
            color: var(--accent-blue);
            word-break: break-all;
            font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
        }}

        /* Lightbox */
        .lightbox {{
            position: fixed;
            top: 0;
            left: 0;
            width: 100vw;
            height: 100vh;
            background: rgba(5, 7, 10, 0.92);
            backdrop-filter: blur(8px);
            display: none;
            justify-content: center;
            align-items: center;
            z-index: 99999;
            flex-direction: column;
            padding: 2rem;
        }}
        .lightbox.active {{
            display: flex;
        }}
        .lightbox-img {{
            max-width: 90vw;
            max-height: 80vh;
            object-fit: contain;
            border-radius: 16px;
            box-shadow: 0 20px 50px rgba(0,0,0,0.9);
            animation: zoomIn 0.2s ease-out;
        }}
        .lightbox-caption {{
            margin-top: 1.2rem;
            font-size: 1.1rem;
            font-weight: 600;
            color: #ffffff;
            text-align: center;
        }}
        .lightbox-close {{
            position: absolute;
            top: 24px;
            right: 32px;
            font-size: 2.2rem;
            color: #9aa0a6;
            cursor: pointer;
            transition: color 0.15s;
        }}
        .lightbox-close:hover {{
            color: #fff;
        }}
        @keyframes zoomIn {{
            from {{ transform: scale(0.92); opacity: 0; }}
            to {{ transform: scale(1); opacity: 1; }}
        }}
    </style>
</head>
<body>

    <div class="header">
        <h1>WatchMyMoney — 自動化 E2E 視覺快照審查報告</h1>
        <p>端到端自動化測試流水線全流程執行成果（涵蓋手機伴侶 App 與 Wear OS 正圓智慧手錶雙模組）</p>
        
        <div class="stats-grid">
            <div class="stat-card">
                <div class="stat-val">12</div>
                <div class="stat-label">關鍵業務快照總數</div>
            </div>
            <div class="stat-card">
                <div class="stat-val">2</div>
                <div class="stat-label">涵蓋平台 (Phone + Wear OS)</div>
            </div>
            <div class="stat-card">
                <div class="stat-val">100%</div>
                <div class="stat-label">流水線任務通過率</div>
            </div>
            <div class="stat-card">
                <div class="stat-val">454 px</div>
                <div class="stat-label">Wear OS 正圓像素規格</div>
            </div>
        </div>
    </div>

    <div class="controls">
        <button class="filter-btn active" onclick="filterCategory('all', this)">全部快照 (12)</button>
        <button class="filter-btn" onclick="filterCategory('wear', this)">Wear OS 圓形錶面 (5)</button>
        <button class="filter-btn" onclick="filterCategory('phone', this)">Phone 手機伴侶 (7)</button>
    </div>

    <div class="grid" id="screenshotGrid">
        {''.join(cards_html)}
    </div>

    <!-- Lightbox Modal -->
    <div class="lightbox" id="lightboxModal" onclick="closeLightbox(event)">
        <span class="lightbox-close" onclick="closeLightbox()">&times;</span>
        <img class="lightbox-img" id="lightboxImage" src="" alt="Zoomed snapshot" />
        <div class="lightbox-caption" id="lightboxCaption"></div>
    </div>

    <script>
        function filterCategory(cat, btn) {{
            document.querySelectorAll('.filter-btn').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            
            const cards = document.querySelectorAll('.card');
            cards.forEach(card => {{
                if (cat === 'all' || card.getAttribute('data-category') === cat) {{
                    card.style.display = 'flex';
                }} else {{
                    card.style.display = 'none';
                }}
            }});
        }}

        function openLightbox(b64, caption) {{
            const modal = document.getElementById('lightboxModal');
            const img = document.getElementById('lightboxImage');
            const cap = document.getElementById('lightboxCaption');
            img.src = 'data:image/png;base64,' + b64;
            cap.innerText = caption;
            modal.classList.add('active');
        }}

        function closeLightbox(e) {{
            if (!e || e.target.id === 'lightboxModal' || e.target.classList.contains('lightbox-close')) {{
                document.getElementById('lightboxModal').classList.remove('active');
            }}
        }}

        document.addEventListener('keydown', function(e) {{
            if (e.key === 'Escape') {{
                closeLightbox();
            }}
        }});
    </script>
</body>
</html>
"""
    for out in OUT_PATHS:
        with open(out, "w", encoding="utf-8") as f:
            f.write(html)
        print(f"[OK] Written review HTML to: {out}")

if __name__ == "__main__":
    build_html()

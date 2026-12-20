package app.islet.client.feature.settings.application
import app.islet.client.core.model.settings.BACKUP_CDN_ID
import app.islet.client.core.domain.SettingsPreferences

internal fun migrateSettings0(prefs: SettingsPreferences) {
        // 新装用户没有任何旧清晰度键；下面几段迁移会替新装用户写 quality，
        // 所以要在写入之前记住“这是首次安装”，移动网络默认档位据此决定。
        val freshInstall = !prefs.contains("quality")
        // 旧版本的独立底栏搜索开关键已合并进界面风格，兼容清理。
        if (prefs.contains("bottom_search")) prefs.edit().remove("bottom_search").apply()
        // 3.6 起首页 Web 推荐默认关闭；老版本把默认值 true 写进了偏好，升级时一次性改回 false。
        if (!prefs.getBoolean("recommend_web_migrated_36", false)) {
            prefs.edit()
                .putBoolean("recommend_web", false)
                .putBoolean("recommend_web_migrated_36", true)
                .apply()
        }
        // 3.7 起默认清晰度为「自动」；只把仍是旧默认 1080P(80) 的用户迁到自动。
        if (!prefs.getBoolean("quality_migrated_37", false)) {
            val editor = prefs.edit().putBoolean("quality_migrated_37", true)
            if (prefs.getInt("quality", 80) == 80) editor.putInt("quality", 0)
            editor.apply()
        }
        // preview-4.3：不再提供 720P 以下的选项，老用户存过的 480P(32) 及更低档迁到 720P。
        if (!prefs.getBoolean("quality_migrated_43", false)) {
            val editor = prefs.edit().putBoolean("quality_migrated_43", true)
            val stored = prefs.getInt("quality", 0)
            if (stored in 1..63) editor.putInt("quality", 64)
            editor.apply()
        }
        // 4.6：默认清晰度拆成无线/移动两项。旧用户两档都先继承原 quality，之后各存各的；
        // 旧 quality 键保留不删，回滚到旧版本时仍能读到原来的单一档位。
        // 新装用户的移动网络默认 720P(64)：不继承“自动”，避免首次播放直接按自动档拉流。
        if (!prefs.getBoolean("quality_split_v1", false)) {
            val legacy = prefs.getInt("quality", 0)
            val editor = prefs.edit().putBoolean("quality_split_v1", true)
            if (!prefs.contains("wifi_quality")) editor.putInt("wifi_quality", legacy)
            if (!prefs.contains("cellular_quality")) {
                editor.putInt("cellular_quality", if (freshInstall) 64 else legacy)
            }
            editor.apply()
        }
        // 3.7 起动态视频自动播放曾默认开启；现在默认改为关闭，这里不再为新装用户写 true。
        // 走过旧版本的用户已经在偏好里存了自己的值，读取时优先用存量。
        // preview-3.9：解码器改为 4 档硬解模式，旧 7 档数值一次性映射过来。
        // 新装没有旧键时直接落到「硬件解码」，不再写自动档。
        if (!prefs.getBoolean("decoder_mode_v2", false)) {
            val mapped = if (!prefs.contains("decoder_mode")) 1 else when (prefs.getInt("decoder_mode", 0)) {
                2 -> 1 // 旧「仅硬件」
                3, 5 -> 2 // 旧「仅软件」「软件优先」
                6 -> 3 // 旧「禁回退」
                else -> 0 // 自动 / 默认 / 硬件优先
            }
            prefs.edit()
                .putInt("decoder_mode", mapped)
                .putBoolean("decoder_mode_v2", true)
                .apply()
        }
        // preview-3.10.0：把旧版本遗留的「首页使用 Web 推荐」迁回 App 推荐一次。
        if (!prefs.getBoolean("recommend_app_v2", false)) {
            prefs.edit()
                .putBoolean("recommend_web", false)
                .putBoolean("recommend_app_v2", true)
                .apply()
        }
        // preview-3.9.5：重新提供「自动」选项；已有手动选择保持不变。
        // 新安装默认「备用URL」：不测速，且比接口原始地址稳定。
        if (!prefs.getBoolean("cdn_auto_v2", false)) {
            if (!prefs.contains("cdn_service")) {
                prefs.edit().putString("cdn_service", BACKUP_CDN_ID).apply()
            }
            prefs.edit().putBoolean("cdn_auto_v2", true).apply()
        }
    }

internal fun migrateSettings1(prefs: SettingsPreferences) {
        // 历史版本曾在这里强制把 blur 置为 true；高级材质现在默认关闭，
        // 所以只清掉崩溃保护标记，不再改写用户的开关值（没存过就走新默认值）。
        if (!prefs.getBoolean("blur_cpu_v1", false)) {
            prefs.edit()
                .putBoolean("blur_pending", false)
                .putBoolean("blur_cpu_v1", true)
                .apply()
        }
    }

/** 空降助手从布尔开关升级为三档下拉：老用户的开关值只映射到「关闭 / 提示」，不擅自开启自动跳过。 */
internal fun migrateSettings2(prefs: SettingsPreferences) {
        // 只有真存过旧布尔键的用户才需要映射；新装用户不写任何值，走默认的「自动跳过」。
        if (!prefs.contains("sponsor_skip_mode") && prefs.contains("sponsor_skip")) {
            prefs.edit().putInt("sponsor_skip_mode", if (prefs.getBoolean("sponsor_skip", true)) 1 else 0).apply()
        }
    }

/** 首页频道默认顺序改成「直播」在「推荐」之前；老用户存量里存的是旧默认顺序时跟着换一次。 */
internal fun migrateSettings3(prefs: SettingsPreferences) {
        if (prefs.getBoolean("home_channel_order_migrated", false)) return
        val legacyDefault = "recommend,live,popular,bangumi,cinema"
        val editor = prefs.edit().putBoolean("home_channel_order_migrated", true)
        // 只改「从未动过顺序」的用户：自定义过顺序（包含自定义后恰好又排回默认的）不动。
        if (prefs.getString("home_channel_order", null) == legacyDefault) {
            editor.putString("home_channel_order", "live,recommend,popular,bangumi,cinema")
        }
        editor.apply()
    }

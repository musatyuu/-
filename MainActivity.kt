@file:Suppress("SpellCheckingInspection")

package com.example.trainwatcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val PREFS_NAME = "train_watcher_prefs"
private const val PREF_LINE_NOTIFY_CONFIGS = "line_notify_configs_v1"
private const val PREF_DAILY_THROUGH_TT_CACHE = "daily_through_tt_cache_v2"
private const val PREF_DRAWER_LINE_EXPANDED = "drawer_line_expanded_v1"
private const val PREF_DRAWER_NOTIFY_EXPANDED = "drawer_notify_expanded_v1"
private const val PREF_ALERT_SNAPSHOT = "local_alert_snapshot_v1"

private const val ODPT_LICENSE_NOTICE =
    "本アプリは公共交通オープンデータセンター（ODPT）の公開データをもとにしています。データの正確性・完全性・リアルタイム性は保証されません。"
private const val APP_DISCLAIMER_NOTICE =
    "鉄道事業者公式のアプリではありません。運行情報・遅延・直通結合・終着駅時刻の補完表示は参考情報としてご利用ください。"
private val OTHER_NOTES: List<Pair<String, String>> = listOf(
    "ライセンス (ODPT)" to ODPT_LICENSE_NOTICE,
    "利用上の注意" to APP_DISCLAIMER_NOTICE,
    "キャッシュ・更新" to "時刻表・直通結合結果は端末内キャッシュに保存されます。反映されない場合は右上の更新ボタンから再取得してください。"
)

data class LineNotifySetting(
    val notifySuspended: Boolean = true,
    val notifyDestChanged: Boolean = true,
    val notifyDelay: Boolean = true,
    val delayThresholdMinutes: Int = 5
) {
    val anyEnabled: Boolean
        get() = notifySuspended || notifyDestChanged || notifyDelay

    val allEnabled: Boolean
        get() = notifySuspended && notifyDestChanged && notifyDelay

    fun withAllEnabled(enabled: Boolean): LineNotifySetting {
        return copy(
            notifySuspended = enabled,
            notifyDestChanged = enabled,
            notifyDelay = enabled
        )
    }
}

val NOTIFIABLE_LINES: List<LineFilter> = listOf(
    LineFilter.CHUO_RAPID,
    LineFilter.CHUO_MAIN,
    LineFilter.CHUO_SOBU,
    LineFilter.OME,
    LineFilter.ITSUKAICHI
)

enum class LineFilter(
    val label: String,
    val badgeCode: String,
    val badgeColor: Color,
    val lineColor: Color,
    val badgeTextColor: Color = Color.White,
    val primaryRailwayId: String = "odpt.Railway:JR-East.ChuoRapid",
    val topicSuffix: String = ""
) {
    CHUO_RAPID(
        label = "中央線快速",
        badgeCode = "JC",
        badgeColor = Color(0xFFE85A1B),
        lineColor = Color(0xFFE85A1B),
        primaryRailwayId = "odpt.Railway:JR-East.ChuoRapid",
        topicSuffix = "chuo_rapid"
    ),
    CHUO_MAIN(
        label = "中央本線",
        badgeCode = "JC",
        badgeColor = Color(0xFF1E63B8),
        lineColor = Color(0xFF1E63B8),
        primaryRailwayId = "odpt.Railway:JR-East.Chuo",
        topicSuffix = "chuo_main"
    ),
    CHUO_SOBU(
        label = "中央・総武線",
        badgeCode = "JB",
        badgeColor = Color(0xFFF6C400),
        lineColor = Color(0xFFF6C400),
        badgeTextColor = Color.Black,
        primaryRailwayId = "odpt.Railway:JR-East.ChuoSobuLocal",
        topicSuffix = "chuo_sobu"
    ),
    OME(
        label = "青梅線",
        badgeCode = "JC",
        badgeColor = Color(0xFFE85A1B),
        lineColor = Color(0xFFE85A1B),
        primaryRailwayId = "odpt.Railway:JR-East.Ome",
        topicSuffix = "ome"
    ),
    ITSUKAICHI(
        label = "五日市線",
        badgeCode = "JC",
        badgeColor = Color(0xFFE85A1B),
        lineColor = Color(0xFFE85A1B),
        primaryRailwayId = "odpt.Railway:JR-East.Itsukaichi",
        topicSuffix = "itsukaichi"
    );

    fun requestRailwayIds(): List<String> {
        return when (this) {
            CHUO_RAPID -> listOf(
                "odpt.Railway:JR-East.ChuoRapid",
                "odpt.Railway:JR-East.Ome",
                "odpt.Railway:JR-East.Chuo"
            )
            OME -> listOf(
                "odpt.Railway:JR-East.Ome",
                "odpt.Railway:JR-East.ChuoRapid",
                "odpt.Railway:JR-East.Itsukaichi"
            )
            CHUO_MAIN -> listOf(
                "odpt.Railway:JR-East.Chuo",
                "odpt.Railway:JR-East.ChuoRapid"
            )
            ITSUKAICHI -> listOf(
                "odpt.Railway:JR-East.Itsukaichi",
                "odpt.Railway:JR-East.Ome",
                "odpt.Railway:JR-East.ChuoRapid"
            )
            else -> listOf(primaryRailwayId)
        }
    }

    companion object {
        val REGISTERED_RAILWAYS: List<String> = listOf(
            "odpt.Railway:JR-East.ChuoRapid",
            "odpt.Railway:JR-East.Chuo",
            "odpt.Railway:JR-East.ChuoSobuLocal",
            "odpt.Railway:JR-East.Ome",
            "odpt.Railway:JR-East.Itsukaichi"
        )
        private val REGISTERED_RAILWAY_SET: Set<String> = REGISTERED_RAILWAYS.toSet()

        fun isRegisteredRailway(railwayId: String): Boolean = railwayId.trim() in REGISTERED_RAILWAY_SET
    }
}

enum class StatusFilter(val label: String) {
    ALL("すべて"), DELAYED("遅延中"), DEST_CHANGED("行先変更"), NORMAL("平常運転")
}

enum class DayKind(val label: String) {
    WEEKDAY("平日"), HOLIDAY("土休日")
}

private enum class MainViewTab(val label: String) {
    OPERATION("運行情報"), STATION_TIMETABLE("駅時刻表")
}

private data class TimetableStationOption(val stationKey: String, val stationName: String, val stationCode: String? = null)

private data class StationTimetableEntry(
    val hour: Int,
    val minuteText: String,
    val sortMinutes: Int,
    val train: TrainUiItem,
    val isDelayedOriginal: Boolean = false,
    val isDelayedAdjusted: Boolean = false
)

private data class TimetableEntryData(
    val entryKey: String = "",
    val trainNumber: String = "",
    val railDirection: String = "",
    val stops: List<StationStopUi>,
    val trainType: String? = null,
    val destination: String? = null,
    val dayKind: DayKind? = null,
    val railway: String = "",
    val isThroughStitched: Boolean = false,
    val throughLabel: String? = null
)

private data class MemoryTimetableCache(
    val cacheKey: String,
    val dayKind: DayKind,
    val operationDayKey: String,
    val trainTimetables: Map<String, List<StationStopUi>>,
    val timetableEntries: Map<String, TimetableEntryData> = emptyMap(),
    val throughApplied: Boolean = false
)

@Volatile
private var memoryTimetableCache: MemoryTimetableCache? = null

data class OperationInfoUi(
    val status: String = "平常運転",
    val text: String = "",
    val isSuspendedFlag: Boolean = false
)

data class StationStopUi(
    val stationKey: String,
    val stationName: String,
    val scheduledArr: String?,
    val scheduledDep: String?,
    val estimatedArr: String?,
    val estimatedDep: String?,
    val isPassing: Boolean = false,
    val hasMarkerBefore: Boolean = false,
    val isAtStation: Boolean = false,
    val throughLineLabel: String? = null
) {
    val hasArrivalTime: Boolean get() = !scheduledArr.isNullOrBlank() || !estimatedArr.isNullOrBlank()
    val hasDepartureTime: Boolean get() = !scheduledDep.isNullOrBlank() || !estimatedDep.isNullOrBlank()
    val hasAnyTime: Boolean get() = hasArrivalTime || hasDepartureTime
}

data class TrainUiItem(
    val trainNumber: String,
    val trainType: String,
    val destination: String,
    val scheduledDestination: String = "",
    val isDestinationChanged: Boolean = false,
    val destinationKey: String,
    val originStationKey: String,
    val fromStation: String,
    val toStation: String,
    val currentLocation: String,
    val railDirection: String,
    val delayMinutes: Int?,
    val status: String,
    val railway: String = "",
    val railwayLabel: String = "",
    val dayKind: DayKind? = null,
    val stops: List<StationStopUi> = emptyList()
)

private data class FetchResult(
    val trains: List<TrainUiItem>,
    val operationInfoByLine: Map<LineFilter, OperationInfoUi>,
    val timetablesMap: Map<String, List<StationStopUi>>,
    val timetableEntries: Map<String, TimetableEntryData> = emptyMap(),
    val fromTimetableCache: Boolean = false
)

private data class DelayBadgeStyle(
    val text: String,
    val bgColor: Color,
    val textColor: Color,
    val isOnTime: Boolean = false
)

private fun resolveDelayBadgeStyle(statusText: String, delayMinutes: Int?, isExtra: Boolean): DelayBadgeStyle = when {
    isExtra -> DelayBadgeStyle("臨時", Color(OperationStatus.EXTRA_TRAIN.colorHex), Color(0xFF0C1924))
    statusText == "運休" -> DelayBadgeStyle("運休", Color(0xFFD62828), Color.White)
    delayMinutes == null -> DelayBadgeStyle("遅れ - 分", Color(0xFF3A3A42), Color.White)
    delayMinutes <= 0 -> DelayBadgeStyle("定時", Color(0xFF1F7A3E), Color.White, isOnTime = true)
    delayMinutes <= 5 -> DelayBadgeStyle("遅れ $delayMinutes 分", Color(0xFFE67E22), Color.White)
    else -> DelayBadgeStyle("遅れ $delayMinutes 分", Color(0xFFD62828), Color.White)
}

private val WEST_OF_TAKAO_KEYS: Set<String> = setOf(
    "sagamiko", "fujino", "uenohara", "shiotsu", "yanagawa", "torisawa", "otsuki", "saruhashi", "sasago",
    "kaiyamato", "katsunumabudokyo", "enzan", "higashiyamanashi", "yamanashishi", "kasugaicho", "isawaonsen",
    "sakaori", "kofu", "ryuo", "shiozaki", "nirasaki", "shinpu", "anayama", "hinoharu", "nagasaka",
    "kobuchizawa", "shinano-sakai", "shinanosakai", "fujimi", "suzuran-no-sato", "suzurannosato", "aoyagi",
    "chino", "kami-suwa", "kamisuwa", "shimo-suwa", "shimosuwa", "okaya", "midoriko", "shiojiri", "hirooka",
    "murai", "hirata", "minami-matsumoto", "minamimatsumoto", "matsumoto"
)
private val CHUO_RAPID_EAST_OF_TACHIKAWA_KEYS: Set<String> = setOf(
    "tokyo", "kanda", "ochanomizu", "yotsuya", "shinjuku", "nakano", "koenji", "asagaya", "ogikubo",
    "nishiogikubo", "kichijoji", "mitaka", "musashisakai", "higashikoganei", "musashikoganei", "kokubunji",
    "nishi-kokubunji", "nishikokubunji", "kunitachi"
)
private val CHUO_WEST_OF_TACHIKAWA_KEYS: Set<String> =
    setOf("hino", "toyoda", "hachioji", "nishihachioji", "takao") + WEST_OF_TAKAO_KEYS
private val OME_LINE_STATION_KEYS: Set<String> = setOf(
    "nishi-tachikawa", "nishitachikawa", "higashi-nakagami", "higashinakagami", "nakagami", "akishima", "haijima",
    "ushihama", "fussa", "hamura", "ozaku", "kabe", "higashi-ome", "higashiome", "ome", "miyanohira",
    "hinatawada", "ishigamimae", "futamatao", "ikusa", "sawai", "mitake", "kawai", "kori",
    "hato-no-su", "hatonosu", "shiromaru", "okutama"
)
private val ITSUKAICHI_LINE_STATION_KEYS: Set<String> = setOf(
    "kumagawa", "higashi-akiru", "higashiakiru", "akigawa", "musashi-hikida", "musashihikida",
    "musashi-masudo", "musashimasudo", "musashi-masuko", "musashimasuko", "masuko",
    "musashi-itsukaichi", "musashiitsukaichi"
)
private val LINE_TERMINAL_STATION_KEYS: Set<String> = setOf(
    "tokyo", "shinjuku", "nakano", "mitaka", "musashikoganei", "kokubunji", "tachikawa", "toyoda", "hachioji",
    "takao", "otsuki", "kofu", "nirasaki", "kobuchizawa", "kamisuwa", "shiojiri", "matsumoto",
    "haijima", "kabe", "ome", "okutama", "musashi-itsukaichi", "musashiitsukaichi",
    "ochanomizu", "kinshicho", "nishifunabashi", "nishi-funabashi", "tsudanuma", "makuhari", "chiba"
)

private val STATION_KEY_TO_JA: Map<String, String> = mapOf(
    "tokyo" to "東京", "kanda" to "神田", "ochanomizu" to "御茶ノ水", "yotsuya" to "四ツ谷", "shinjuku" to "新宿",
    "yoyogi" to "代々木", "sendagaya" to "千駄ケ谷", "shinano-machi" to "信濃町", "shinanomachi" to "信濃町",
    "ichigaya" to "市ケ谷", "iidabashi" to "飯田橋", "suidobashi" to "水道橋", "okubo" to "大久保", "nakano" to "中野",
    "higashi-nakano" to "東中野", "higashinakano" to "東中野", "koenji" to "高円寺", "asagaya" to "阿佐ケ谷",
    "ogikubo" to "荻窪", "nishiogikubo" to "西荻窪", "kichijoji" to "吉祥寺", "mitaka" to "三鷹",
    "musashisakai" to "武蔵境", "higashikoganei" to "東小金井", "musashikoganei" to "武蔵小金井", "kokubunji" to "国分寺",
    "nishi-kokubunji" to "西国分寺", "nishikokubunji" to "西国分寺", "kunitachi" to "国立", "tachikawa" to "立川",
    "hino" to "日野", "toyoda" to "豊田", "hachioji" to "八王子", "nishihachioji" to "西八王子", "takao" to "高尾",
    "sagamiko" to "相模湖", "fujino" to "藤野", "uenohara" to "上野原", "shiotsu" to "四方津", "yanagawa" to "梁川",
    "torisawa" to "鳥沢", "otsuki" to "大月", "kawaguchiko" to "河口湖", "saruhashi" to "猿橋", "sasago" to "笹子",
    "kaiyamato" to "甲斐大和", "katsunumabudokyo" to "勝沼ぶどう郷", "enzan" to "塩山", "higashiyamanashi" to "東山梨",
    "yamanashishi" to "山梨市", "kasugaicho" to "春日居町", "isawaonsen" to "石和温泉", "sakaori" to "酒折",
    "kofu" to "甲府", "ryuo" to "竜王", "shiozaki" to "塩崎", "nirasaki" to "韮崎", "shinpu" to "新府",
    "anayama" to "穴山", "hinoharu" to "日野春", "nagasaka" to "長坂", "kobuchizawa" to "小淵沢",
    "shinano-sakai" to "信濃境", "shinanosakai" to "信濃境", "fujimi" to "富士見", "suzuran-no-sato" to "すずらんの里",
    "suzurannosato" to "すずらんの里", "aoyagi" to "青柳", "chino" to "茅野", "kami-suwa" to "上諏訪",
    "kamisuwa" to "上諏訪", "shimo-suwa" to "下諏訪", "shimosuwa" to "下諏訪", "okaya" to "岡谷", "midoriko" to "みどり湖",
    "shiojiri" to "塩尻", "hirooka" to "広丘", "murai" to "村井", "hirata" to "平田", "minami-matsumoto" to "南松本",
    "minamimatsumoto" to "南松本", "matsumoto" to "松本", "akihabara" to "秋葉原", "asakusabashi" to "浅草橋",
    "ryogoku" to "両国", "kinshicho" to "錦糸町", "kameido" to "亀戸", "hirai" to "平井", "shin-koiwa" to "新小岩",
    "shinkoiwa" to "新小岩", "koiwa" to "小岩", "ichikawa" to "市川", "motoyawata" to "本八幡",
    "shimousanakayama" to "下総中山", "shimosanakayama" to "下総中山", "nishi-funabashi" to "西船橋",
    "nishifunabashi" to "西船橋", "funabashi" to "船橋", "higashi-funabashi" to "東船橋", "higashifunabashi" to "東船橋",
    "tsudanuma" to "津田沼", "makuharihongo" to "幕張本郷", "makuhari" to "幕張", "shin-kemigawa" to "新検見川",
    "shinkemigawa" to "新検見川", "kemigawa" to "検見川", "inage" to "稲毛", "nishi-chiba" to "西千葉",
    "nishichiba" to "西千葉", "shin-narashino" to "新習志野", "kaihinmakuhari" to "海浜幕張", "chiba" to "千葉",
    "nishi-tachikawa" to "西立川", "nishitachikawa" to "西立川", "higashi-nakagami" to "東中神",
    "higashinakagami" to "東中神", "nakagami" to "中神", "akishima" to "昭島", "haijima" to "拝島",
    "ushihama" to "牛浜", "fussa" to "福生", "hamura" to "羽村", "ozaku" to "小作", "kabe" to "河辺",
    "higashi-ome" to "東青梅", "higashiome" to "東青梅", "ome" to "青梅", "miyanohira" to "宮ノ平",
    "hinatawada" to "日向和田", "ishigamimae" to "石神前", "futamatao" to "二俣尾", "ikusa" to "軍畑",
    "sawai" to "沢井", "mitake" to "御嶽", "kawai" to "川井", "kori" to "古里", "hato-no-su" to "鳩ノ巣",
    "hatonosu" to "鳩ノ巣", "shiromaru" to "白丸", "okutama" to "奥多摩", "kumagawa" to "熊川",
    "higashi-akiru" to "東秋留", "higashiakiru" to "東秋留", "akigawa" to "秋川", "musashi-hikida" to "武蔵引田",
    "musashihikida" to "武蔵引田", "hikida" to "引田", "musashi-masudo" to "武蔵増戸", "musashimasudo" to "武蔵増戸",
    "musashi-masuko" to "武蔵増戸", "musashimasuko" to "武蔵増戸", "masuko" to "武蔵増戸",
    "musashi-itsukaichi" to "武蔵五日市", "musashiitsukaichi" to "武蔵五日市"
)

private val JA_TO_STATION_KEY: Map<String, String> = buildMap {
    for ((k, v) in STATION_KEY_TO_JA) put(v, k)
    put("阿佐ヶ谷", "asagaya")
}

private val ROUTE_STATION_SEQUENCES: List<List<String>> = listOf(
    listOf(
        "tokyo", "kanda", "ochanomizu", "suidobashi", "iidabashi", "ichigaya", "yotsuya", "shinanomachi",
        "sendagaya", "yoyogi", "shinjuku", "okubo", "higashinakano", "nakano", "koenji", "asagaya", "ogikubo",
        "nishiogikubo", "kichijoji", "mitaka", "musashisakai", "higashikoganei", "musashikoganei", "kokubunji",
        "nishikokubunji", "kunitachi", "tachikawa", "hino", "toyoda", "hachioji", "nishihachioji", "takao"
    ),
    listOf(
        "tachikawa", "nishitachikawa", "higashinakagami", "nakagami", "akishima", "haijima", "ushihama", "fussa",
        "hamura", "ozaku", "kabe", "higashiome", "ome", "miyanohira", "hinatawada", "ishigamimae", "futamatao",
        "ikusa", "sawai", "mitake", "kawai", "kori", "hatonosu", "shiromaru", "okutama"
    ),
    listOf("haijima", "kumagawa", "higashiakiru", "akigawa", "musashihikida", "musashimasudo", "musashiitsukaichi")
)

private val FIXED_JP_HOLIDAY_MMDD: Set<String> = setOf(
    "01-01", "02-11", "02-23", "04-29", "05-03", "05-04", "05-05", "08-11", "11-03", "11-23"
)

private fun isUnrelatedForeignRailwayKey(rawRailway: String?, rawLabel: String? = null): Boolean {
    val combined = "${rawRailway.orEmpty().trim()} ${rawLabel.orEmpty().trim()}".lowercase(Locale.ROOT)
    if (combined.isBlank()) return false
    return listOf(
        "joban", "常磐", "yamanote", "山手", "keihin", "京浜", "keiyo", "京葉", "musashino", "武蔵野",
        "nambu", "南武", "yokohama", "横浜", "saikyo", "埼京", "shonan", "湘南", "tokaido", "東海道",
        "utsunomiya", "宇都宮", "takasaki", "高崎"
    ).any { combined.contains(it) } ||
            (combined.contains("sobu") && !combined.contains("chuosobu") && !combined.contains("中央・総武") && !combined.contains("中央総武"))
}

private fun isAllowedForSelectedLine(item: TrainUiItem, selectedLine: LineFilter): Boolean {
    if (isUnrelatedForeignRailwayKey(item.railway, item.railwayLabel)) return false
    val r = item.railway.trim()
    if (r.isNotEmpty() && !LineFilter.isRegisteredRailway(r) &&
        !r.contains("Chuo", true) && !r.contains("Ome", true) && !r.contains("Itsukaichi", true)
    ) return false

    val stopKeys = item.stops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
    val destKey = canonicalStationKey(item.destinationKey).ifEmpty { canonicalStationKey(item.destination) }
    val fromKey = canonicalStationKey(item.fromStation)
    val toKey = canonicalStationKey(item.toStation)
    val locKeys = splitLocationStations(item.currentLocation).map { canonicalStationKey(it) }
    val allKeys = (stopKeys + destKey + fromKey + toKey + locKeys).filter { it.isNotEmpty() }

    val hasItsukaichiStation = allKeys.any { it in ITSUKAICHI_LINE_STATION_KEYS } ||
            item.destination.contains("武蔵五日市")
    val hasOmeOnlyStation = allKeys.any { it in OME_LINE_STATION_KEYS } ||
            listOf("青梅", "奥多摩", "拝島", "河辺", "御嶽").any { item.destination.contains(it) }
    val hasChuoMainOnly = r.endsWith(".Chuo", true) ||
            item.railwayLabel.contains("中央本線") ||
            (endsWithM(item.trainNumber) && (destKey in WEST_OF_TAKAO_KEYS || fromKey in WEST_OF_TAKAO_KEYS || toKey in WEST_OF_TAKAO_KEYS))

    return when (selectedLine) {
        LineFilter.CHUO_RAPID -> {
            if (hasItsukaichiStation) return false
            if (hasChuoMainOnly) return false
            if (r.contains("Ome", true) && !r.contains("ChuoRapid", true)) return false
            if (hasOmeOnlyStation && !r.contains("ChuoRapid", true) &&
                allKeys.none { it in CHUO_RAPID_EAST_OF_TACHIKAWA_KEYS }
            ) return false
            r.contains("ChuoRapid", true) || resolveLineFilter(item) == LineFilter.CHUO_RAPID
        }
        LineFilter.CHUO_MAIN -> {
            hasChuoMainOnly || resolveRegisteredLineFilter(item) == LineFilter.CHUO_MAIN
        }
        LineFilter.OME -> {
            r.contains("Ome", true) || item.railwayLabel.contains("青梅") ||
                    (hasOmeOnlyStation && !hasItsukaichiStation)
        }
        LineFilter.ITSUKAICHI -> {
            hasItsukaichiStation || r.contains("Itsukaichi", true) || item.railwayLabel.contains("五日市")
        }
        LineFilter.CHUO_SOBU -> {
            r.contains("ChuoSobu", true) || item.railwayLabel.contains("総武") || resolveLineFilter(item) == LineFilter.CHUO_SOBU
        }
    }
}

private fun currentOperationDayKey(date: Date = Date()): String {
    val cal = Calendar.getInstance(Locale.JAPAN).apply { time = date }
    if (cal.get(Calendar.HOUR_OF_DAY) < 4) cal.add(Calendar.DAY_OF_MONTH, -1)
    return SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN).format(cal.time)
}

private fun loadMemoryTimetable(cacheKey: String, dayKind: DayKind, operationDayKey: String): MemoryTimetableCache? {
    val current = memoryTimetableCache ?: return null
    return if (current.cacheKey == cacheKey && current.dayKind == dayKind &&
        current.operationDayKey == operationDayKey && current.trainTimetables.isNotEmpty()
    ) current else null
}

private fun saveMemoryTimetable(
    cacheKey: String,
    dayKind: DayKind,
    operationDayKey: String,
    trainTimetables: Map<String, List<StationStopUi>>,
    timetableEntries: Map<String, TimetableEntryData>,
    throughApplied: Boolean
) {
    if (trainTimetables.isNotEmpty()) {
        memoryTimetableCache = MemoryTimetableCache(
            cacheKey = cacheKey,
            dayKind = dayKind,
            operationDayKey = operationDayKey,
            trainTimetables = trainTimetables,
            timetableEntries = timetableEntries,
            throughApplied = throughApplied
        )
    }
}

private fun stopToJson(stop: StationStopUi): JSONObject = JSONObject().apply {
    put("stationKey", stop.stationKey)
    put("stationName", stop.stationName)
    put("scheduledArr", stop.scheduledArr ?: JSONObject.NULL)
    put("scheduledDep", stop.scheduledDep ?: JSONObject.NULL)
    put("estimatedArr", stop.estimatedArr ?: JSONObject.NULL)
    put("estimatedDep", stop.estimatedDep ?: JSONObject.NULL)
    put("isPassing", stop.isPassing)
    put("hasMarkerBefore", stop.hasMarkerBefore)
    put("isAtStation", stop.isAtStation)
    put("throughLineLabel", stop.throughLineLabel ?: JSONObject.NULL)
}

private fun jsonToStop(obj: JSONObject): StationStopUi = StationStopUi(
    stationKey = obj.optString("stationKey", ""),
    stationName = obj.optString("stationName", ""),
    scheduledArr = obj.optString("scheduledArr", "").takeIf { it.isNotBlank() && it != "null" },
    scheduledDep = obj.optString("scheduledDep", "").takeIf { it.isNotBlank() && it != "null" },
    estimatedArr = obj.optString("estimatedArr", "").takeIf { it.isNotBlank() && it != "null" },
    estimatedDep = obj.optString("estimatedDep", "").takeIf { it.isNotBlank() && it != "null" },
    isPassing = obj.optBoolean("isPassing", false),
    hasMarkerBefore = obj.optBoolean("hasMarkerBefore", false),
    isAtStation = obj.optBoolean("isAtStation", false),
    throughLineLabel = obj.optString("throughLineLabel", "").takeIf { it.isNotBlank() && it != "null" }
)

private fun saveDailyThroughTimetableCache(
    context: Context,
    cacheKey: String,
    dayKind: DayKind,
    operationDayKey: String,
    entries: Map<String, TimetableEntryData>
) {
    runCatching {
        val stitchedOnly = entries.values
            .filter { it.isThroughStitched && it.stops.isNotEmpty() }
            .distinctBy { it.entryKey.ifBlank { "${it.railway}::${normalizeExactTrainNumber(it.trainNumber)}" } }
        val arr = JSONArray()
        for (e in stitchedOnly) {
            val stopsArr = JSONArray()
            for (s in e.stops) stopsArr.put(stopToJson(s))
            arr.put(JSONObject().apply {
                put("entryKey", e.entryKey)
                put("trainNumber", e.trainNumber)
                put("railDirection", e.railDirection)
                put("trainType", e.trainType ?: JSONObject.NULL)
                put("destination", e.destination ?: JSONObject.NULL)
                put("railway", e.railway)
                put("throughLabel", e.throughLabel ?: JSONObject.NULL)
                put("stops", stopsArr)
            })
        }
        val payload = JSONObject().apply {
            put("operationDayKey", operationDayKey)
            put("dayKind", dayKind.name)
            put("cacheKey", cacheKey)
            put("entries", arr)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(PREF_DAILY_THROUGH_TT_CACHE, payload.toString())
        }
    }
}

private fun loadDailyThroughTimetableCache(
    context: Context,
    cacheKey: String,
    dayKind: DayKind,
    operationDayKey: String
): Map<String, TimetableEntryData> {
    return runCatching {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(PREF_DAILY_THROUGH_TT_CACHE, null) ?: return emptyMap()
        val root = JSONObject(raw)
        if (root.optString("operationDayKey") != operationDayKey) return emptyMap()
        if (root.optString("dayKind") != dayKind.name) return emptyMap()
        if (root.optString("cacheKey") != cacheKey) return emptyMap()
        val arr = root.optJSONArray("entries") ?: return emptyMap()
        val map = mutableMapOf<String, TimetableEntryData>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val stopsArr = obj.optJSONArray("stops") ?: continue
            val stops = mutableListOf<StationStopUi>()
            for (j in 0 until stopsArr.length()) {
                stops.add(jsonToStop(stopsArr.optJSONObject(j) ?: continue))
            }
            if (stops.isEmpty()) continue
            val entryKey = obj.optString("entryKey", "")
            val trainNumber = obj.optString("trainNumber", "")
            val railway = obj.optString("railway", "")
            val data = TimetableEntryData(
                entryKey = entryKey,
                trainNumber = trainNumber,
                railDirection = obj.optString("railDirection", ""),
                stops = stops,
                trainType = obj.optString("trainType", "").takeIf { it.isNotBlank() && it != "null" },
                destination = obj.optString("destination", "").takeIf { it.isNotBlank() && it != "null" },
                dayKind = dayKind,
                railway = railway,
                isThroughStitched = true,
                throughLabel = obj.optString("throughLabel", "").takeIf { it.isNotBlank() && it != "null" }
            )
            if (entryKey.isNotBlank()) map[entryKey] = data
            val exact = normalizeExactTrainNumber(trainNumber)
            if (exact.isNotBlank()) {
                map[exact] = data
                if (railway.isNotBlank()) map["$railway::$exact"] = data
            }
        }
        map
    }.getOrDefault(emptyMap())
}

private fun defaultLineNotifyMap(): Map<LineFilter, LineNotifySetting> = NOTIFIABLE_LINES.associateWith { LineNotifySetting() }

private fun loadLineNotifyConfigs(context: Context): Map<LineFilter, LineNotifySetting> {
    val base = defaultLineNotifyMap().toMutableMap()
    val rawJson = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(PREF_LINE_NOTIFY_CONFIGS, null) ?: return base
    return try {
        val obj = JSONObject(rawJson)
        for (lf in NOTIFIABLE_LINES) {
            val sub = obj.optJSONObject(lf.name) ?: continue
            val current = base[lf] ?: LineNotifySetting()
            base[lf] = LineNotifySetting(
                sub.optBoolean("notifySuspended", current.notifySuspended),
                sub.optBoolean("notifyDestChanged", current.notifyDestChanged),
                sub.optBoolean("notifyDelay", current.notifyDelay),
                sub.optInt("delayThresholdMinutes", current.delayThresholdMinutes).coerceIn(1, 240)
            )
        }
        base
    } catch (_: Exception) {
        base
    }
}

private fun saveLineNotifyConfigs(context: Context, configs: Map<LineFilter, LineNotifySetting>) {
    val root = JSONObject()
    for (lf in NOTIFIABLE_LINES) {
        val s = configs[lf] ?: LineNotifySetting()
        root.put(lf.name, JSONObject().apply {
            put("notifySuspended", s.notifySuspended)
            put("notifyDestChanged", s.notifyDestChanged)
            put("notifyDelay", s.notifyDelay)
            put("delayThresholdMinutes", s.delayThresholdMinutes.coerceIn(1, 240))
        })
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putString(PREF_LINE_NOTIFY_CONFIGS, root.toString()) }
}

private fun syncTopicSubscriptions(configs: Map<LineFilter, LineNotifySetting>) {
    runCatching {
        val messaging = FirebaseMessaging.getInstance()
        var anyEnabled = false
        for (lf in NOTIFIABLE_LINES) {
            val s = configs[lf] ?: LineNotifySetting()
            val topic = "train_alerts_${lf.topicSuffix}"
            if (s.anyEnabled) {
                anyEnabled = true
                messaging.subscribeToTopic(topic)
            } else {
                messaging.unsubscribeFromTopic(topic)
            }
        }
        if (anyEnabled) messaging.subscribeToTopic("train_alerts") else messaging.unsubscribeFromTopic("train_alerts")
    }
}

private fun loadDrawerExpandedState(context: Context, key: String, defaultValue: Boolean): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(key, defaultValue)

private fun saveDrawerExpandedState(context: Context, key: String, expanded: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
        putBoolean(key, expanded)
    }
}

private fun dispatchLocalAlertsIfNeeded(
    context: Context,
    trains: List<TrainUiItem>,
    configs: Map<LineFilter, LineNotifySetting>
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        if (!granted) return
    }
    runCatching {
        TrainMessagingService.ensureNotificationChannel(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevJson = prefs.getString(PREF_ALERT_SNAPSHOT, "{}") ?: "{}"
        val prevObj = JSONObject(prevJson)
        val nextObj = JSONObject()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        var emitted = 0
        for (train in trains) {
            val line = resolveLineFilter(train)
            val cfg = configs[line] ?: continue
            if (!cfg.anyEnabled) continue

            val alertKind = when {
                cfg.notifySuspended && train.status == "運休" -> "SUSPENDED"
                cfg.notifyDestChanged && (train.isDestinationChanged || train.status == "行先変更") -> "DEST_CHANGED"
                cfg.notifyDelay && (train.delayMinutes ?: 0) >= cfg.delayThresholdMinutes -> "DELAY_${train.delayMinutes}"
                else -> null
            } ?: continue

            val key = "${line.name}_${normalizeExactTrainNumber(train.trainNumber).ifBlank { train.trainNumber }}"
            val signature = "$alertKind|${train.destination}"
            nextObj.put(key, signature)

            if (prevObj.optString(key, "") == signature) continue
            if (emitted >= 5) continue

            val title = "${line.label} ${train.trainNumber} 運行情報"
            val body = when {
                alertKind == "SUSPENDED" -> "${train.destination.ifBlank { "行先不明" }}行が運休の可能性があります"
                alertKind == "DEST_CHANGED" -> "行先変更: ${train.destination.ifBlank { "行先不明" }}行"
                else -> "${train.destination.ifBlank { "行先不明" }}行が ${train.delayMinutes} 分遅延しています"
            }
            val notif = androidx.core.app.NotificationCompat.Builder(context, TrainMessagingService.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
                .build()
            nm.notify(key.hashCode(), notif)
            emitted++
        }

        prefs.edit { putString(PREF_ALERT_SNAPSHOT, nextObj.toString()) }
    }
}

private fun isJapaneseHolidayOrWeekend(date: Date = Date()): Boolean {
    val cal = Calendar.getInstance(Locale.JAPAN).apply { time = date }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) return true
    val mmdd = String.format(Locale.US, "%02d-%02d", cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    return mmdd in FIXED_JP_HOLIDAY_MMDD
}

private fun currentDayKind(date: Date = Date()): DayKind = if (isJapaneseHolidayOrWeekend(date)) DayKind.HOLIDAY else DayKind.WEEKDAY

private fun detectDayKindFromText(raw: String?): DayKind? {
    if (raw.isNullOrBlank()) return null
    val s = raw.lowercase(Locale.ROOT)
    return when {
        listOf("saturdayholiday", "saturday_holiday", "holiday", "saturday", "sunday", "土休日", "休日", "土曜", "日曜").any { s.contains(it) } -> DayKind.HOLIDAY
        s.contains("weekday") || s.contains("平日") -> DayKind.WEEKDAY
        else -> null
    }
}

private fun cleanStationToken(raw: String?): String = raw.orEmpty().trim().removeSuffix("行").removeSuffix("ゆき").trim()

private fun extractStationKey(raw: String?): String {
    val cleaned = cleanStationToken(raw)
    if (cleaned.isEmpty()) return ""
    JA_TO_STATION_KEY[cleaned]?.let { return it }
    return cleaned.substringAfterLast('.').substringAfterLast(':').lowercase(Locale.ROOT)
}

private fun canonicalStationKey(raw: String?): String = extractStationKey(raw).replace("-", "")

private fun fallbackRomanizedStationToJapanese(rawToken: String): String {
    val cleaned = cleanStationToken(rawToken)
    if (cleaned.isEmpty() || STATION_KEY_TO_JA.containsValue(cleaned)) return cleaned
    val work = cleaned.removePrefix("odpt.Station:JR-East.ChuoRapid.").removePrefix("odpt.Station:JR-East.Chuo.")
        .removePrefix("odpt.Station:JR-East.ChuoSobuLocal.").removePrefix("odpt.Station:JR-East.Ome.")
        .removePrefix("odpt.Station:JR-East.Itsukaichi.").removePrefix("odpt.Station:JR-East.")
        .removePrefix("odpt.Station:").substringAfterLast('.').substringAfterLast(':').replace("-", "").trim()
    return STATION_KEY_TO_JA[work.lowercase(Locale.ROOT)] ?: cleaned
}

private fun toDisplayStationName(raw: String?): String {
    val cleaned = cleanStationToken(raw)
    if (cleaned.isEmpty()) return ""
    if (STATION_KEY_TO_JA.containsValue(cleaned)) return cleaned
    val key = extractStationKey(cleaned)
    return STATION_KEY_TO_JA[key] ?: STATION_KEY_TO_JA[key.replace("-", "")] ?: fallbackRomanizedStationToJapanese(cleaned)
}

private fun endsWithM(trainNumber: String): Boolean = trainNumber.trim().endsWith("M", ignoreCase = true)

private fun normalizeExactTrainNumber(raw: String): String {
    val tok = extractTrainNumberToken(raw).ifEmpty { raw.trim() }.uppercase(Locale.ROOT)
    if (tok.isEmpty()) return ""
    val match = Regex("""^0*([0-9]+)([A-Za-z]*)$""").find(tok) ?: return tok
    val num = match.groupValues[1].ifEmpty { "0" }
    val suf = match.groupValues[2]
    return "$num$suf"
}

private fun isExactSameTrainNumber(a: String, b: String): Boolean {
    val na = normalizeExactTrainNumber(a)
    val nb = normalizeExactTrainNumber(b)
    return na.isNotEmpty() && na == nb
}

private fun classifyExplicitTrainType(rawType: String?): String? {
    val t = rawType.orEmpty().trim()
    if (t.isEmpty()) return null
    val tail = t.substringAfterLast(':').substringAfterLast('.').trim()
    val compactAll = t.lowercase(Locale.ROOT).replace(Regex("""[^a-z0-9ぁ-んァ-ヶ一-龠]"""), "")
    val compactTail = tail.lowercase(Locale.ROOT).replace(Regex("""[^a-z0-9ぁ-んァ-ヶ一-龠]"""), "")
    return when {
        t.contains("通勤特快") || t.contains("通勤特別快速") || compactTail.contains("commuterspecialrapid") || compactAll.contains("commuterspecialrapid") -> "通勤特快"
        t.contains("ホリデー快速") || compactTail.contains("holidayrapid") || compactAll.contains("holidayrapid") -> "ホリデー快速"
        t.contains("通勤快速") || compactTail.contains("commuterrapid") || compactAll.contains("commuterrapid") -> "通勤快速"
        t.contains("青梅特快") || compactTail.contains("omespecialrapid") || compactAll.contains("omespecialrapid") -> "青梅特快"
        t.contains("中央特快") || compactTail.contains("chuospecialrapid") || compactAll.contains("chuospecialrapid") -> "中央特快"
        t.contains("特別快速") || compactTail.contains("specialrapid") || compactAll.contains("specialrapid") -> "特別快速"
        t.contains("快速") || compactTail.equals("rapid", true) || compactTail.endsWith("rapid", true) || compactAll.endsWith("rapid", true) -> "快速"
        t.contains("特急") || t.contains("ライナー") || compactTail.contains("limitedexpress") || compactAll.contains("limitedexpress") -> "特急"
        t.contains("各駅停車") || t.contains("普通") || compactTail.equals("local", true) || compactAll.endsWith("local", true) -> "各駅停車"
        else -> null
    }
}

private fun inferTrainTypeFromContext(rawType: String?): String {
    classifyExplicitTrainType(rawType)?.let { return it }
    val trimmed = rawType.orEmpty().trim()
    return if (trimmed.isNotEmpty()) trimmed.substringAfterLast(':').substringAfterLast('.').ifEmpty { trimmed } else "各駅停車"
}

private fun normalizeTrainTypeLabel(rawType: String?): String = inferTrainTypeFromContext(rawType)

private fun resolveTrainTypeBadgeColor(typeLabel: String): Color = when (normalizeTrainTypeLabel(typeLabel)) {
    "各駅停車" -> Color(0xFF3A3A44)
    "快速" -> Color(0xFFE85A1B)
    "中央特快" -> Color(0xFF1E45B8)
    "青梅特快" -> Color(0xFF1F7A3E)
    "通勤特快" -> Color(0xFFE81A7C)
    "通勤快速" -> Color(0xFF8E24AA)
    "ホリデー快速" -> Color(0xFFEE58C4)
    "特別快速" -> Color(0xFF00838F)
    "特急" -> Color(0xFFD32F2F)
    else -> Color(0xFF4A5568)
}

private fun resolveTrainTypeTextColor(typeLabel: String): Color = when (normalizeTrainTypeLabel(typeLabel)) {
    "各駅停車" -> Color(0xFFE5E7EB)
    "快速" -> Color(0xFFFF7A3D)
    "中央特快" -> Color(0xFF1E45B8)
    "青梅特快" -> Color(0xFF4ADE80)
    "通勤特快" -> Color(0xFFFF5CA8)
    "通勤快速" -> Color(0xFF8E24AA)
    "ホリデー快速" -> Color(0xFFEE58C4)
    "特別快速" -> Color(0xFF2DD4BF)
    "特急" -> Color(0xFFFF6B6B)
    else -> Color(0xFFCBD5E1)
}

private fun resolveTrainTypeLegendCode(typeLabel: String): String? = when (normalizeTrainTypeLabel(typeLabel)) {
    "快速" -> null
    "各駅停車" -> "[各]"
    "中央特快" -> "[中]"
    "青梅特快" -> "[青]"
    "通勤特快", "通勤快速" -> "[通]"
    "特急" -> "[特]"
    "ホリデー快速" -> "[ホ]"
    "特別快速" -> "[特]"
    else -> "他"
}

private fun resolveTimetableTopAnnotation(train: TrainUiItem, isInbound: Boolean): String? {
    val typeCode = resolveTrainTypeLegendCode(train.trainType)
    val destCode = resolveDestinationAnnotation(train.destination, isInbound)
    return when {
        typeCode != null && destCode != null -> "$typeCode$destCode"
        typeCode != null -> typeCode
        destCode != null -> destCode
        else -> null
    }
}

private fun resolveDestinationAnnotation(destinationRaw: String, isInbound: Boolean): String? {
    val name = toDisplayStationName(destinationRaw).ifEmpty { destinationRaw.trim() }
    return when {
        name.contains("東京") -> null
        name.contains("新宿") -> "新"
        name.contains("中野") -> "中"
        name.contains("三鷹") -> "三"
        name.contains("武蔵小金井") -> "小"
        name.contains("国分寺") -> "国"
        name.contains("立川") -> "立"
        name.contains("豊田") -> "豊"
        name.contains("八王子") -> "八"
        name.contains("高尾") -> if (isInbound) "高" else null
        name.contains("拝島") -> "拝"
        name.contains("河辺") -> "辺"
        name.contains("青梅") -> "青"
        name.contains("御嶽") -> "御"
        name.contains("奥多摩") -> "奥"
        name.contains("武蔵五日市") -> "五"
        name.contains("箱根ヶ崎") -> "箱"
        name.contains("高麗川") -> "高"
        name.contains("富士山") -> "富"
        name.contains("富士急ハイランド") -> "富"
        name.contains("大月") -> "大"
        name.contains("河口湖") -> "河"
        name.contains("甲府") -> "甲"
        name.contains("松本") -> "松"
        else -> "他"
    }
}

private fun extractDestinationString(tObj: JSONObject): String {
    val direct = extractFirstNonBlankString(tObj, "destination", "destinationName", "odpt:destinationStation", "destinationStation").orEmpty()
    if (direct.isNotEmpty()) return direct
    for (key in listOf("odpt:destinationStation", "destinationStation")) {
        when (val v = tObj.opt(key)) {
            is String -> if (v.trim().isNotEmpty()) return v.trim()
            is JSONArray -> for (i in 0 until v.length()) {
                val item = v.optString(i, "").trim()
                if (item.isNotEmpty()) return item
            }
        }
    }
    return ""
}

private fun nowFormatted(): String = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN).format(Date())

private fun parseTimeToMinutes(timeText: String?): Int? {
    if (timeText.isNullOrBlank()) return null
    val match = Regex("""^(\d{1,2}):(\d{2})""").find(timeText.trim()) ?: return null
    return match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
}

private fun addMinutesToTimeText(timeText: String?, delayMinutes: Int): String? {
    if (timeText.isNullOrBlank() || delayMinutes <= 0) return null
    val match = Regex("""^(\d{1,2}):(\d{2})""").find(timeText.trim()) ?: return null
    val total = ((match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt() + delayMinutes) % 1440 + 1440) % 1440
    return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
}

private fun trimReturnTailIfNeeded(stops: List<StationStopUi>): List<StationStopUi> {
    if (stops.size < 3) return stops
    val keys = stops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
    // 終点付近で A -> B -> A のように折り返している場合、折り返し以降を落とす
    for (i in 1 until keys.lastIndex) {
        if (keys[i - 1].isNotEmpty() && keys[i - 1] == keys[i + 1] && keys[i] != keys[i - 1]) {
            return stops.subList(0, i + 1)
        }
    }
    return stops
}

private fun ensureDestinationStopPresent(
    stops: List<StationStopUi>,
    destinationRaw: String,
    destinationKeyRaw: String
): List<StationStopUi> {
    if (stops.isEmpty()) return stops
    val trimmed = trimReturnTailIfNeeded(stops)
    val destName = toDisplayStationName(destinationRaw.ifBlank { destinationKeyRaw })
    val destKey = canonicalStationKey(destinationKeyRaw).ifEmpty { canonicalStationKey(destName) }
    if (destName.isBlank() || destKey.isBlank()) return trimmed

    // すでにリスト内にあるならそのまま（時刻の捏造・末尾追記はしない）
    if (trimmed.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == destKey }) {
        return trimmed
    }

    // 時刻なしの駅名だけ補完（scheduledArr / estimatedArr は null のまま）
    return trimmed + StationStopUi(
        stationKey = destKey,
        stationName = destName,
        scheduledArr = null,
        scheduledDep = null,
        estimatedArr = null,
        estimatedDep = null,
        isPassing = false,
        hasMarkerBefore = false,
        isAtStation = false
    )
}

private data class GapStationRule(
    val stationA: String,
    val stationB: String,
    val missingKey: String,
    val missingName: String
)

private val TIMELINE_GAP_STATION_RULES: List<GapStationRule> = listOf(
    GapStationRule("musashihikida", "musashiitsukaichi", "musashimasudo", "武蔵増戸"),
    GapStationRule("shimousanakayama", "makuharihongo", "nishifunabashi", "西船橋")
)

private fun insertMissingGapStations(stops: List<StationStopUi>): List<StationStopUi> {
    if (stops.size < 2) return stops
    val result = mutableListOf<StationStopUi>()
    val existingKeys = stops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }.toMutableSet()

    for (i in 0 until stops.size - 1) {
        val cur = stops[i]
        val next = stops[i + 1]
        result.add(cur)

        val curKey = canonicalStationKey(cur.stationKey.ifBlank { cur.stationName })
        val nextKey = canonicalStationKey(next.stationKey.ifBlank { next.stationName })

        val rule = TIMELINE_GAP_STATION_RULES.firstOrNull { r ->
            (curKey == r.stationA && nextKey == r.stationB) ||
                    (curKey == r.stationB && nextKey == r.stationA)
        }
        if (rule != null && rule.missingKey !in existingKeys) {
            result.add(
                StationStopUi(
                    stationKey = rule.missingKey,
                    stationName = rule.missingName,
                    scheduledArr = null,
                    scheduledDep = null,
                    estimatedArr = null,
                    estimatedDep = null,
                    isPassing = false,
                    hasMarkerBefore = false,
                    isAtStation = false
                )
            )
            existingKeys.add(rule.missingKey)
        }
    }
    result.add(stops.last())
    return result
}

private fun sortStopsByScheduleOrder(
    stops: List<StationStopUi>,
    isInbound: Boolean
): List<StationStopUi> {
    if (stops.size <= 1) return stops

    // 同一駅の重複を畳み込み（時刻がある方を優先して残す）
    val deduped = LinkedHashMap<String, StationStopUi>()
    for (stop in stops) {
        val key = canonicalStationKey(stop.stationKey.ifBlank { stop.stationName }).ifEmpty { stop.stationName }
        val prev = deduped[key]
        deduped[key] = if (prev == null) stop else mergeStopAtJunction(prev, stop)
    }

    val list = deduped.values.toList()
    val timedIndices = list.mapIndexedNotNull { idx, stop ->
        val raw = stop.scheduledDep ?: stop.scheduledArr ?: stop.estimatedDep ?: stop.estimatedArr
        val m = Regex("""^(\d{1,2}):(\d{2})""").find(raw.orEmpty().trim()) ?: return@mapIndexedNotNull null
        val sortMin = scheduleSortMinutes(m.groupValues[1].toInt(), m.groupValues[2].toInt())
        idx to sortMin
    }
    if (timedIndices.size < 2) return insertMissingGapStations(list)

    // 時刻あり駅を基準に並べ替え（上りは降順寄り・下りは昇順寄りの意図を尊重しつつ、基本は時刻順）
    val comparator = Comparator<Pair<Int, StationStopUi>> { (idxA, a), (idxB, b) ->
        val tA = parseSortMinutesForStop(a)
        val tB = parseSortMinutesForStop(b)
        when {
            tA != null && tB != null && tA != tB -> tA.compareTo(tB)
            tA != null && tB == null -> -1
            tA == null && tB != null -> 1
            else -> idxA.compareTo(idxB)
        }
    }

    val sorted = list.mapIndexed { idx, stop -> idx to stop }
        .sortedWith(comparator)
        .map { it.second }

    val ordered = if (isInbound && sorted.first().stationName == "東京") sorted else sorted
    return insertMissingGapStations(ordered)
}

private fun parseSortMinutesForStop(stop: StationStopUi): Int? {
    val raw = stop.scheduledDep ?: stop.scheduledArr ?: stop.estimatedDep ?: stop.estimatedArr ?: return null
    val m = Regex("""^(\d{1,2}):(\d{2})""").find(raw.trim()) ?: return null
    return scheduleSortMinutes(m.groupValues[1].toInt(), m.groupValues[2].toInt())
}

private fun insertPassingStations(stops: List<StationStopUi>): List<StationStopUi> {
    if (stops.size < 2) return stops
    val result = mutableListOf<StationStopUi>()
    for (i in 0 until stops.size - 1) {
        val current = stops[i]
        val next = stops[i + 1]
        result.add(current)
        val curKey = canonicalStationKey(current.stationKey.ifBlank { current.stationName })
        val nextKey = canonicalStationKey(next.stationKey.ifBlank { next.stationName })
        if (curKey.isEmpty() || nextKey.isEmpty() || curKey == nextKey) continue
        for (seq in ROUTE_STATION_SEQUENCES) {
            val idx1 = seq.indexOf(curKey)
            val idx2 = seq.indexOf(nextKey)
            if (idx1 >= 0 && idx2 >= 0 && abs(idx2 - idx1) > 1) {
                val step = if (idx2 > idx1) 1 else -1
                var p = idx1 + step
                while (p != idx2) {
                    val passKey = seq[p]
                    val passName = toDisplayStationName(passKey)
                    if (passName.isNotBlank()) result.add(StationStopUi(passKey, passName, null, null, null, null, isPassing = true))
                    p += step
                }
                break
            }
        }
    }
    result.add(stops.last())
    return result
}

private fun makeMissingStationStop(key: String, name: String): StationStopUi = StationStopUi(
    stationKey = key,
    stationName = name,
    scheduledArr = null,
    scheduledDep = null,
    estimatedArr = null,
    estimatedDep = null,
    isPassing = false,
    hasMarkerBefore = false,
    isAtStation = false
)

private fun insertMissingStationsForTimeline(stops: List<StationStopUi>): List<StationStopUi> {
    if (stops.isEmpty()) return stops

    val rules: List<Triple<Set<String>, Set<String>, Pair<String, String>>> = listOf(
        // 五日市線: 武蔵引田 <-> 武蔵五日市の間に武蔵増戸
        Triple(
            setOf("musashihikida", "hikida"),
            setOf("musashiitsukaichi"),
            "musashimasudo" to "武蔵増戸"
        ),
        // 総武緩行線: 西船橋 <-> 本八幡の間に下総中山
        Triple(
            setOf("nishifunabashi"),
            setOf("motoyawata"),
            "shimousanakayama" to "下総中山"
        ),
        // 総武緩行線: 幕張 <-> 津田沼の間に幕張本郷
        Triple(
            setOf("makuhari"),
            setOf("tsudanuma"),
            "makuharihongo" to "幕張本郷"
        )
    )

    var result = stops
    for ((sideA, sideB, missing) in rules) {
        val (missingKey, missingName) = missing
        val keys = result.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
        if (missingKey in keys || keys.any { it == missingName }) continue

        val next = mutableListOf<StationStopUi>()
        var inserted = false
        for (i in result.indices) {
            val cur = result[i]
            next.add(cur)
            if (i < result.lastIndex) {
                val k1 = canonicalStationKey(cur.stationKey.ifBlank { cur.stationName })
                val k2 = canonicalStationKey(result[i + 1].stationKey.ifBlank { result[i + 1].stationName })
                val between = (k1 in sideA && k2 in sideB) || (k1 in sideB && k2 in sideA)
                if (between) {
                    next.add(makeMissingStationStop(missingKey, missingName))
                    inserted = true
                }
            }
        }
        if (!inserted) {
            // 隣接していなくても片側だけ存在する場合の保険（例: 武蔵引田の直後 / 武蔵五日市の直前）
            val idxA = keys.indexOfFirst { it in sideA }
            val idxB = keys.indexOfFirst { it in sideB }
            if (idxA >= 0 && idxB >= 0 && abs(idxB - idxA) == 1) {
                val pos = minOf(idxA, idxB) + 1
                next.add(pos, makeMissingStationStop(missingKey, missingName))
            }
        }
        result = next
    }
    return result
}

private fun splitStopsIntoRunSegments(stops: List<StationStopUi>): List<List<StationStopUi>> {
    if (stops.isEmpty()) return emptyList()
    val segments = mutableListOf<MutableList<StationStopUi>>()
    var current = mutableListOf<StationStopUi>()
    var seen = mutableSetOf<String>()
    var prevMins: Int? = null
    for (stop in stops) {
        val key = canonicalStationKey(stop.stationKey.ifBlank { stop.stationName }).ifEmpty { stop.stationName }
        val mins = parseTimeToMinutes(stop.scheduledDep ?: stop.scheduledArr)
        val newSeg = current.isNotEmpty() && (
                (key in seen && prevMins != null && mins != null && abs(mins - prevMins) > 60) ||
                        (prevMins != null && mins != null && (mins - prevMins) < -240 && (mins - prevMins) > -1140)
                )
        if (newSeg) {
            segments.add(current)
            current = mutableListOf()
            seen = mutableSetOf()
            prevMins = null
        }
        current.add(stop)
        seen.add(key)
        if (mins != null) prevMins = mins
    }
    if (current.isNotEmpty()) segments.add(current)
    return segments
}

private fun deduplicateStopsOnSameRun(stops: List<StationStopUi>, targetDayKind: DayKind = currentDayKind()): List<StationStopUi> {
    if (stops.size <= 1) return stops
    val segments = splitStopsIntoRunSegments(stops)
    if (segments.size <= 1) return stops
    val idx = if (targetDayKind == DayKind.HOLIDAY) 0 else segments.lastIndex
    return segments.getOrElse(idx) { segments.first() }
}

private fun mergeStopAtJunction(first: StationStopUi, second: StationStopUi): StationStopUi = StationStopUi(
    stationKey = first.stationKey.ifEmpty { second.stationKey },
    stationName = first.stationName.ifEmpty { second.stationName },
    scheduledArr = first.scheduledArr ?: second.scheduledArr,
    scheduledDep = second.scheduledDep ?: first.scheduledDep,
    estimatedArr = first.estimatedArr ?: second.estimatedArr,
    estimatedDep = second.estimatedDep ?: first.estimatedDep,
    isPassing = first.isPassing && second.isPassing,
    hasMarkerBefore = first.hasMarkerBefore || second.hasMarkerBefore,
    isAtStation = first.isAtStation || second.isAtStation,
    throughLineLabel = first.throughLineLabel ?: second.throughLineLabel
)

private fun stitchStopsAtJunction(primaryStops: List<StationStopUi>, continuationStops: List<StationStopUi>, junctionKey: String): List<StationStopUi> {
    if (continuationStops.isEmpty()) return primaryStops
    val startIdx = continuationStops.indexOfFirst { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == junctionKey }
    val tail = if (startIdx >= 0) continuationStops.subList(startIdx, continuationStops.size) else continuationStops
    if (primaryStops.isEmpty()) return tail
    val pIdx = primaryStops.indexOfFirst { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == junctionKey }
    val tailKey = canonicalStationKey(tail.first().stationKey.ifBlank { tail.first().stationName })
    return if (pIdx >= 0 && tailKey == junctionKey) {
        primaryStops.subList(0, pIdx) + mergeStopAtJunction(primaryStops[pIdx], tail.first()) + tail.drop(1)
    } else primaryStops + tail
}

private fun normalizeStitchedRouteOrder(
    stops: List<StationStopUi>,
    railDirection: String,
    destination: String
): List<StationStopUi> {
    if (stops.size <= 1) return stops
    val isInbound = isInboundDirection(railDirection)
    val destKey = canonicalStationKey(destination)

    // 同一駅の重複を畳み込み、時刻情報を残す（通過フラグは明示的に通過のものだけ維持）
    val deduped = LinkedHashMap<String, StationStopUi>()
    for (stop in stops) {
        val key = canonicalStationKey(stop.stationKey.ifBlank { stop.stationName })
        if (key.isEmpty()) continue
        val prev = deduped[key]
        deduped[key] = if (prev == null) stop else mergeStopAtJunction(prev, stop)
    }

    // 五日市線支線（拝島〜武蔵五日市）が途中に入り込んでいる場合、行先が武蔵五日市なら末尾へ寄せる
    val list = deduped.values.toMutableList()
    if (!isInbound && destKey in ITSUKAICHI_LINE_STATION_KEYS) {
        val haijimaIdx = list.indexOfFirst { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == "haijima" }
        val branch = list.filter {
            val k = canonicalStationKey(it.stationKey.ifBlank { it.stationName })
            k in ITSUKAICHI_LINE_STATION_KEYS || k == "musashiitsukaichi"
        }
        if (haijimaIdx >= 0 && branch.isNotEmpty()) {
            list.removeAll(branch)
            val insertAt = (haijimaIdx + 1).coerceAtMost(list.size)
            list.addAll(insertAt, branch)
        }
    }

    // 時刻が逆行している末尾の折り返し/別区間を落とす（支線駅・時刻あり駅は保護）
    val cleaned = mutableListOf<StationStopUi>()
    var lastMins: Int? = null
    for (stop in list) {
        val mins = parseTimeToMinutes(stop.scheduledDep ?: stop.scheduledArr)
        val k = canonicalStationKey(stop.stationKey.ifBlank { stop.stationName })
        val isBranchStop = k in ITSUKAICHI_LINE_STATION_KEYS || k == "musashiitsukaichi"
        if (lastMins != null && mins != null && mins + 180 < lastMins && !isBranchStop && !stop.hasAnyTime) {
            if (cleaned.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == destKey } && k != destKey) {
                continue
            }
        }
        cleaned.add(stop)
        if (mins != null) lastMins = mins
    }

    return cleaned
}

private fun sortStopsByScheduleOrder(
    stops: List<StationStopUi>,
    railDirection: String,
    destination: String
): List<StationStopUi> {
    if (stops.size <= 1) return stops
    val base = normalizeStitchedRouteOrder(stops, railDirection, destination)
    val destKey = canonicalStationKey(destination)

    // 同一終着駅が既に出たあとに、それより大きく前の時刻へ戻るセグメントを落とす
    val trimmed = mutableListOf<StationStopUi>()
    var seenDest = false
    var prevSortMins: Int? = null
    for (stop in base) {
        val k = canonicalStationKey(stop.stationKey.ifBlank { stop.stationName })
        val rawMins = parseTimeToMinutes(stop.scheduledDep ?: stop.scheduledArr ?: stop.estimatedDep ?: stop.estimatedArr)
        val sortMins = rawMins?.let { if (it < 4 * 60) it + 1440 else it }

        if (seenDest && k != destKey && sortMins != null && prevSortMins != null && sortMins + 30 < prevSortMins) {
            continue
        }
        trimmed.add(stop)
        if (sortMins != null) prevSortMins = sortMins
        if (destKey.isNotEmpty() && k == destKey) seenDest = true
    }

    // 時刻を持つ駅を基準に単調増加へ並べ替え、時刻なし駅は直前/直後の位置を維持
    val indexedWithTime = trimmed.mapIndexedNotNull { idx, stop ->
        val rawMins = parseTimeToMinutes(stop.scheduledDep ?: stop.scheduledArr ?: stop.estimatedDep ?: stop.estimatedArr)
        rawMins?.let { idx to (if (it < 4 * 60) it + 1440 else it) }
    }
    if (indexedWithTime.size >= 2) {
        val isOutOfOrder = indexedWithTime.zipWithNext().any { (a, b) -> a.second > b.second + 180 }
        if (isOutOfOrder) {
            val anchored = trimmed.sortedWith(compareBy { stop ->
                val rawMins = parseTimeToMinutes(stop.scheduledDep ?: stop.scheduledArr ?: stop.estimatedDep ?: stop.estimatedArr)
                rawMins?.let { if (it < 4 * 60) it + 1440 else it } ?: Int.MAX_VALUE
            })
            return anchored
        }
    }
    return trimmed
}

private fun mergeMatchingTrainStops(baseStops: List<StationStopUi>, candidateStops: List<StationStopUi>, destKey: String): List<StationStopUi> {
    if (candidateStops.isEmpty()) return baseStops
    if (baseStops.isEmpty()) return candidateStops
    val baseKeys = baseStops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }.toSet()
    val junction = listOf("tachikawa", "nishitachikawa", "kokubunji", "haijima", "shinjuku", "tokyo", "mitaka", "ome", "hachioji")
        .firstOrNull { j -> j in baseKeys && candidateStops.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == j } }
    if (junction != null) {
        val candLast = canonicalStationKey(candidateStops.last().stationKey.ifBlank { candidateStops.last().stationName })
        val merged = stitchStopsAtJunction(baseStops, candidateStops, junction)
        if (merged.size > baseStops.size && (destKey.isEmpty() || candLast == destKey || merged.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == destKey })) {
            return merged
        }
    }
    return if (candidateStops.size > baseStops.size) candidateStops else baseStops
}

private fun splitLocationStations(raw: String): List<String> =
    if (raw.isEmpty()) emptyList() else raw.split(Regex("""[→➔⇒・〜~－\-]+""")).map { it.trim() }.filter { it.isNotEmpty() }

private fun resolveOriginStationDisplayName(train: TrainUiItem, displayStops: List<StationStopUi>): String {
    val first = displayStops.firstOrNull()
    val firstKey = first?.let { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }.orEmpty()
    if (!first?.stationName.isNullOrBlank() && (firstKey in ITSUKAICHI_LINE_STATION_KEYS || firstKey in OME_LINE_STATION_KEYS)) {
        return first.stationName
    }
    return toDisplayStationName(train.originStationKey).ifBlank { first?.stationName.orEmpty().ifBlank { toDisplayStationName(train.fromStation) } }
}

private fun resolveThroughConnectionLabel(train: TrainUiItem, lineFilter: LineFilter, stops: List<StationStopUi>): String? {
    val keys = stops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
    val hasChuo = train.railway.contains("ChuoRapid", true) || lineFilter == LineFilter.CHUO_RAPID || lineFilter == LineFilter.CHUO_MAIN
    val hasOme = train.railway.contains("Ome", true) || lineFilter == LineFilter.OME || keys.any { it in OME_LINE_STATION_KEYS }
    val hasItsu = train.railway.contains("Itsukaichi", true) || lineFilter == LineFilter.ITSUKAICHI || keys.any { it in ITSUKAICHI_LINE_STATION_KEYS }
    val inb = isInboundDirection(train.railDirection)
    return when {
        hasChuo && hasOme -> if (inb) "青梅線から中央線へ直通" else "中央線から青梅線へ直通"
        hasOme && hasItsu -> if (inb) "五日市線から青梅・中央線へ直通" else "青梅線から五日市線へ直通"
        else -> null
    }
}

private fun resolveAllowedThroughLabel(
    stops: List<StationStopUi>,
    railDirection: String,
    railway: String,
    destination: String?
): String? {
    if (stops.isEmpty()) return null
    val destName = toDisplayStationName(destination).ifBlank { destination.orEmpty() }
    val destKey = canonicalStationKey(destName)
    val keys = stops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }.toSet()
    val isInbound = isInboundDirection(railDirection)

    val hasChuo = railway.contains("Chuo", true) ||
            keys.any { it in CHUO_RAPID_EAST_OF_TACHIKAWA_KEYS || it == "tachikawa" }
    val hasOme = railway.contains("Ome", true) ||
            keys.any { it in OME_LINE_STATION_KEYS } ||
            destKey in OME_LINE_STATION_KEYS ||
            listOf("青梅", "奥多摩", "拝島", "河辺", "御嶽").any { destName.contains(it) }
    val hasItsukaichi = railway.contains("Itsukaichi", true) ||
            keys.any { it in ITSUKAICHI_LINE_STATION_KEYS } ||
            destKey in ITSUKAICHI_LINE_STATION_KEYS ||
            destName.contains("武蔵五日市")

    return when {
        hasItsukaichi && (hasOme || hasChuo || destName.contains("立川") || destName.contains("拝島") || destName.contains("東京")) ->
            if (isInbound) "五日市線から青梅・中央線へ直通" else "青梅線から五日市線へ直通"
        hasOme ->
            if (isInbound) "青梅線から中央線へ直通" else "中央線から青梅線へ直通"
        hasChuo && destKey in OME_LINE_STATION_KEYS ->
            "中央線から青梅線へ直通"
        else -> null
    }
}

private fun stitchSameTrainNumberEntries(
    baseStops: List<StationStopUi>,
    trainNumber: String,
    railDirection: String,
    candidatesByExactNumber: Map<String, List<TimetableEntryData>>,
    railway: String = "",
    destination: String? = null
): Pair<List<StationStopUi>, String?> {
    if (baseStops.isEmpty() || candidatesByExactNumber.isEmpty()) return baseStops to null
    val allowedLabel = resolveAllowedThroughLabel(baseStops, railDirection, railway, destination)
        ?: return baseStops to null

    val exactNo = normalizeExactTrainNumber(trainNumber)
    if (exactNo.isEmpty()) return baseStops to null

    val isInb = isInboundDirection(railDirection)
    val candidates = candidatesByExactNumber[exactNo].orEmpty().filter { cand ->
        val candNo = normalizeExactTrainNumber(cand.trainNumber.ifEmpty { cand.entryKey })
        cand.stops.isNotEmpty() && candNo == exactNo &&
                (cand.railDirection.isBlank() || isInboundDirection(cand.railDirection) == isInb)
    }
    if (candidates.isEmpty()) return baseStops to null

    var result = baseStops
    var stitched = false
    for (cand in candidates) {
        val prepended = prependEarlierSectionIfMatches(result, cand.stops, currentDayKind())
        if (prepended.size > result.size) {
            result = prepended
            stitched = true
            continue
        }
        val resultKeys = result.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }.toSet()
        val candKeys = cand.stops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }.toSet()
        if (candKeys.all { it in resultKeys }) continue

        val junction = listOf("tachikawa", "nishitachikawa", "kokubunji", "haijima", "ome", "hachioji").firstOrNull { j ->
            j in resultKeys && j in candKeys
        }
        if (junction != null) {
            val merged = stitchStopsAtJunction(result, cand.stops, junction)
            if (merged.size > result.size) {
                result = merged
                stitched = true
                continue
            }
        }

        val resLastKey = canonicalStationKey(result.last().stationKey.ifBlank { result.last().stationName })
        val candFirstKey = canonicalStationKey(cand.stops.first().stationKey.ifBlank { cand.stops.first().stationName })
        val isAdjacent =
            (resLastKey == "kokubunji" && (candFirstKey == "nishikokubunji" || candFirstKey == "kunitachi" || candFirstKey == "tachikawa")) ||
                    (resLastKey == "kunitachi" && (candFirstKey == "tachikawa" || candFirstKey == "nishitachikawa")) ||
                    (resLastKey == "tachikawa" && candFirstKey == "nishitachikawa") ||
                    (resLastKey == "nishitachikawa" && candFirstKey == "tachikawa") ||
                    (resLastKey == "haijima" && candFirstKey == "kumagawa")

        if (isAdjacent) {
            result = result + cand.stops.filter {
                canonicalStationKey(it.stationKey.ifBlank { it.stationName }) !in resultKeys
            }
            stitched = true
        }
    }
    return result to (if (stitched) allowedLabel else null)
}

private fun buildCandidatesByExactTrainNumber(timetableEntries: Map<String, TimetableEntryData>): Map<String, List<TimetableEntryData>> {
    if (timetableEntries.isEmpty()) return emptyMap()
    return timetableEntries.values
        .distinctBy { it.entryKey }
        .filter { it.stops.isNotEmpty() }
        .groupBy { normalizeExactTrainNumber(it.trainNumber.ifEmpty { it.entryKey }) }
        .filterKeys { it.isNotEmpty() }
}

private fun applyDailyThroughStitchingToEntries(
    entries: Map<String, TimetableEntryData>,
    dayKind: DayKind
): Map<String, TimetableEntryData> {
    if (entries.isEmpty()) return entries
    val candidatesByExactNumber = buildCandidatesByExactTrainNumber(entries)
    val result = LinkedHashMap<String, TimetableEntryData>(entries.size)
    for ((k, entry) in entries) {
        if (entry.isThroughStitched) {
            result[k] = entry
            continue
        }
        val baseStops = deduplicateStopsOnSameRun(entry.stops, dayKind)
        val (stitchedStops, label) = stitchSameTrainNumberEntries(
            baseStops = baseStops,
            trainNumber = entry.trainNumber.ifEmpty { entry.entryKey },
            railDirection = entry.railDirection,
            candidatesByExactNumber = candidatesByExactNumber,
            railway = entry.railway,
            destination = entry.destination
        )
        val completedStops = ensureDestinationStopPresent(stitchedStops, entry.destination.orEmpty(), entry.destination.orEmpty())
        result[k] = if (label != null) {
            entry.copy(stops = completedStops, isThroughStitched = true, throughLabel = label)
        } else {
            entry.copy(stops = completedStops, isThroughStitched = false)
        }
    }
    return result
}

private fun stitchThroughTrainItems(
    rawTrains: List<TrainUiItem>,
    timetablesMap: Map<String, List<StationStopUi>>,
    timetableEntries: Map<String, TimetableEntryData>
): List<TrainUiItem> {
    if (rawTrains.isEmpty()) return emptyList()
    val candidatesByExactNumber = buildCandidatesByExactTrainNumber(timetableEntries)
    return rawTrains.map { train ->
        val exactNo = normalizeExactTrainNumber(train.trainNumber)
        var mergedStops = train.stops.ifEmpty { matchStopsByTrainNumber(timetablesMap, train.railway, train.trainNumber) }
        val entry = timetableEntries["${train.railway}::$exactNo"] ?: timetableEntries[exactNo]
        val destKey = canonicalStationKey(train.destinationKey).ifEmpty { canonicalStationKey(train.destination) }
        if (entry != null && entry.stops.isNotEmpty() && isAllowedForSelectedLine(train, resolveLineFilter(train))) {
            val sameRail = entry.railway.isBlank() || entry.railway.equals(train.railway, true)
            if (sameRail) mergedStops = mergeMatchingTrainStops(mergedStops, entry.stops, destKey)
        }
        if (entry?.isThroughStitched == true) {
            mergedStops = mergeMatchingTrainStops(mergedStops, entry.stops, destKey)
        } else {
            val (stitched, _) = stitchSameTrainNumberEntries(
                baseStops = mergedStops,
                trainNumber = train.trainNumber,
                railDirection = train.railDirection,
                candidatesByExactNumber = candidatesByExactNumber,
                railway = train.railway,
                destination = train.destination
            )
            mergedStops = stitched
        }
        mergedStops = ensureDestinationStopPresent(mergedStops, train.destination, train.destinationKey)
        val fixedStops = resolveFixedScheduleStops(
            train = train.copy(stops = mergedStops),
            dayKind = train.dayKind ?: currentDayKind(),
            timetablesMap = timetablesMap,
            timetableEntries = timetableEntries
        )
        val chosenStops = if (fixedStops.size >= mergedStops.size) fixedStops else mergedStops
        val originKey = chosenStops.firstOrNull()?.stationKey.orEmpty().ifBlank { train.originStationKey }
        val fromName = chosenStops.firstOrNull()?.stationName.orEmpty().ifBlank { train.fromStation }
        train.copy(
            originStationKey = originKey,
            fromStation = fromName,
            stops = ensureDestinationStopPresent(chosenStops, train.destination, train.destinationKey)
        )
    }
}

private fun shouldPreventFalseSuspension(
    rawStatus: String,
    railway: String,
    fromStation: String,
    toStation: String,
    currentLocation: String,
    destination: String,
    destinationKey: String,
    stops: List<StationStopUi>
): Boolean {
    val locParts = splitLocationStations(currentLocation)
    val fromKey = extractStationKey(fromStation).ifEmpty { locParts.firstOrNull()?.let { extractStationKey(it) }.orEmpty() }
    val toKey = extractStationKey(toStation).ifEmpty { locParts.lastOrNull()?.let { extractStationKey(it) }.orEmpty() }
    val destKey = extractStationKey(destinationKey).ifEmpty { extractStationKey(destination) }
    val lastStopKey = stops.lastOrNull()?.let { it.stationKey.ifBlank { extractStationKey(it.stationName) } }.orEmpty()
    return fromKey in LINE_TERMINAL_STATION_KEYS || toKey in LINE_TERMINAL_STATION_KEYS ||
            destKey == lastStopKey || currentLocation.contains("直通") || rawStatus.contains("直通") ||
            (railway.isNotEmpty() && !LineFilter.isRegisteredRailway(railway))
}

class MainActivity : ComponentActivity() {
    private val workerBaseUrl = "https://odpt-train-watcher.delayna1.workers.dev/api/trains"
    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching { TrainMessagingService.ensureNotificationChannel(this) }
        requestNotificationPermissionIfNeeded()
        syncTopicSubscriptions(loadLineNotifyConfigs(this))
        setContent { TrainMonitorScreen(defaultTitle = LineFilter.CHUO_RAPID.label, apiBaseUrl = workerBaseUrl) }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun buildRailwaysUrl(baseUrl: String, railwayIds: List<String>, dayKind: DayKind = currentDayKind(), includeTimetable: Boolean = true): String {
    val targetIds = railwayIds.filter { it.isNotBlank() }.distinct().ifEmpty { listOf(LineFilter.CHUO_RAPID.primaryRailwayId) }
    val encoded = URLEncoder.encode(targetIds.joinToString(","), "UTF-8")
    val calendarParam = if (dayKind == DayKind.HOLIDAY) "Holiday" else "Weekday"
    val sep = if (baseUrl.contains("?")) "&" else "?"
    val ttParam = if (includeTimetable) "&includeTimetable=1" else "&includeTimetable=0"
    return "$baseUrl${sep}railways=$encoded&calendar=$calendarParam$ttParam"
}

private fun isInboundDirection(railDirection: String): Boolean =
    railDirection.contains("Inbound", true) || railDirection.contains("Westbound", true) ||
            railDirection.contains("上り") || railDirection.contains("西行")

enum class OperationStatus(val label: String, val colorHex: Long) {
    EXTRA_TRAIN("臨時列車", 0xFF38BDF8),
    DELAYED("遅延中", 0xFFFF9800),
    SUSPENDED("運休", 0xFFEF4444),
    DEST_CHANGED("行先変更", 0xFFA855F7),
    NORMAL("平常運転", 0xFF22C55E)
}

private val EXTRA_TRAIN_NUMBER_REGEX = Regex("""(\d+)""")

fun isExtraTrainNumber(trainNumber: String): Boolean {
    val num = EXTRA_TRAIN_NUMBER_REGEX.find(trainNumber)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return false
    return num in 7000..9999
}

private fun normalizeTrainStatus(rawStatus: String, delayMinutes: Int?, preventSuspension: Boolean = false, trainNumber: String = ""): String {
    if (isExtraTrainNumber(trainNumber)) return OperationStatus.EXTRA_TRAIN.label
    val trimmed = rawStatus.trim()
    val delayVal = delayMinutes ?: 0
    val explicitCancel = trimmed == "運休" || trimmed.equals("Cancelled", true) || trimmed.equals("Suspended", true)
    return when {
        explicitCancel && !preventSuspension -> "運休"
        trimmed == "行先変更" || trimmed.contains("行先") -> "行先変更"
        trimmed == "臨時列車" || trimmed.contains("臨時") -> OperationStatus.EXTRA_TRAIN.label
        delayVal > 0 || trimmed.contains("遅延") || trimmed.contains("遅れ") -> "遅延"
        else -> "平常運転"
    }
}

private fun resolveLineFilter(item: TrainUiItem): LineFilter {
    if (item.railway.contains("Itsukaichi", true) || item.railwayLabel.contains("五日市")) return LineFilter.ITSUKAICHI
    if (item.railway.contains("ChuoSobu", true) || item.railwayLabel.contains("総武")) return LineFilter.CHUO_SOBU
    if (item.railway.contains("Ome", true) || item.railwayLabel.contains("青梅")) return LineFilter.OME
    return resolveRegisteredLineFilter(item)
}

private fun resolveRegisteredLineFilter(item: TrainUiItem): LineFilter {
    val destKey = canonicalStationKey(item.destinationKey).ifEmpty { canonicalStationKey(item.destination) }
    val fromKey = canonicalStationKey(item.fromStation)
    val toKey = canonicalStationKey(item.toStation)
    if (item.railway.contains("Itsukaichi", true) || destKey in ITSUKAICHI_LINE_STATION_KEYS || fromKey in ITSUKAICHI_LINE_STATION_KEYS || toKey in ITSUKAICHI_LINE_STATION_KEYS) return LineFilter.ITSUKAICHI
    if (item.railway.contains("Ome", true) || destKey in OME_LINE_STATION_KEYS || fromKey in OME_LINE_STATION_KEYS || toKey in OME_LINE_STATION_KEYS) return LineFilter.OME
    if (item.railway.contains("ChuoSobu", true)) return LineFilter.CHUO_SOBU
    if (item.railway.endsWith(".Chuo", true) && endsWithM(item.trainNumber)) return LineFilter.CHUO_MAIN
    if (destKey in WEST_OF_TAKAO_KEYS || fromKey in WEST_OF_TAKAO_KEYS || toKey in WEST_OF_TAKAO_KEYS) return LineFilter.CHUO_MAIN
    return LineFilter.CHUO_RAPID
}

private fun mapRailwayIdToLineFilter(railwayId: String): LineFilter? {
    val r = railwayId.trim()
    if (isUnrelatedForeignRailwayKey(r, null)) return null
    return when {
        r.endsWith(".ChuoRapid", true) -> LineFilter.CHUO_RAPID
        r.endsWith(".Chuo", true) -> LineFilter.CHUO_MAIN
        r.contains("ChuoSobu", true) -> LineFilter.CHUO_SOBU
        r.endsWith(".Ome", true) -> LineFilter.OME
        r.endsWith(".Itsukaichi", true) -> LineFilter.ITSUKAICHI
        else -> null
    }
}

private fun formatDetailHeaderTitle(lineFilter: LineFilter): String =
    if (lineFilter == LineFilter.CHUO_RAPID) "中央線快速電車" else lineFilter.label

private fun buildTimetableStationsForLine(lineFilter: LineFilter): List<TimetableStationOption> = when (lineFilter) {
    LineFilter.OME -> listOf(
        TimetableStationOption("tokyo", "東京", "JC01"), TimetableStationOption("shinjuku", "新宿", "JC05"),
        TimetableStationOption("mitaka", "三鷹", "JC12"), TimetableStationOption("kokubunji", "国分寺", "JC16"),
        TimetableStationOption("tachikawa", "立川", "JC19"), TimetableStationOption("nishitachikawa", "西立川", "JC51"),
        TimetableStationOption("higashinakagami", "東中神", "JC52"), TimetableStationOption("nakagami", "中神", "JC53"),
        TimetableStationOption("akishima", "昭島", "JC54"), TimetableStationOption("haijima", "拝島", "JC55"),
        TimetableStationOption("ushihama", "牛浜", "JC56"), TimetableStationOption("fussa", "福生", "JC57"),
        TimetableStationOption("hamura", "羽村", "JC58"), TimetableStationOption("ozaku", "小作", "JC59"),
        TimetableStationOption("kabe", "河辺", "JC60"), TimetableStationOption("higashiome", "東青梅", "JC61"),
        TimetableStationOption("ome", "青梅", "JC62"), TimetableStationOption("miyanohira", "宮ノ平", "JC63"),
        TimetableStationOption("hinatawada", "日向和田", "JC64"), TimetableStationOption("ishigamimae", "石神前", "JC65"),
        TimetableStationOption("futamatao", "二俣尾", "JC66"), TimetableStationOption("ikusa", "軍畑", "JC67"),
        TimetableStationOption("sawai", "沢井", "JC68"), TimetableStationOption("mitake", "御嶽", "JC69"),
        TimetableStationOption("kawai", "川井", "JC70"), TimetableStationOption("kori", "古里", "JC71"),
        TimetableStationOption("hatonosu", "鳩ノ巣", "JC72"), TimetableStationOption("shiromaru", "白丸", "JC73"),
        TimetableStationOption("okutama", "奥多摩", "JC74")
    )
    LineFilter.ITSUKAICHI -> listOf(
        TimetableStationOption("haijima", "拝島", "JC55"), TimetableStationOption("kumagawa", "熊川", "JC71"),
        TimetableStationOption("higashiakiru", "東秋留", "JC72"), TimetableStationOption("akigawa", "秋川", "JC73"),
        TimetableStationOption("musashihikida", "武蔵引田", "JC74"), TimetableStationOption("musashimasudo", "武蔵増戸", "JC75"),
        TimetableStationOption("musashiitsukaichi", "武蔵五日市", "JC76")
    )
    LineFilter.CHUO_SOBU -> listOf(
        TimetableStationOption("mitaka", "三鷹", "JB01"), TimetableStationOption("kichijoji", "吉祥寺", "JB02"),
        TimetableStationOption("nishiogikubo", "西荻窪", "JB03"), TimetableStationOption("ogikubo", "荻窪", "JB04"),
        TimetableStationOption("asagaya", "阿佐ケ谷", "JB05"), TimetableStationOption("koenji", "高円寺", "JB06"),
        TimetableStationOption("nakano", "中野", "JB07"), TimetableStationOption("higashinakano", "東中野", "JB08"),
        TimetableStationOption("okubo", "大久保", "JB09"), TimetableStationOption("shinjuku", "新宿", "JB10"),
        TimetableStationOption("yoyogi", "代々木", "JB11"), TimetableStationOption("sendagaya", "千駄ケ谷", "JB12"),
        TimetableStationOption("shinanomachi", "信濃町", "JB13"), TimetableStationOption("yotsuya", "四ツ谷", "JB14"),
        TimetableStationOption("ichigaya", "市ケ谷", "JB15"), TimetableStationOption("iidabashi", "飯田橋", "JB16"),
        TimetableStationOption("suidobashi", "水道橋", "JB17"), TimetableStationOption("ochanomizu", "御茶ノ水", "JB18"),
        TimetableStationOption("akihabara", "秋葉原", "JB19"), TimetableStationOption("asakusabashi", "浅草橋", "JB20"),
        TimetableStationOption("ryogoku", "両国", "JB21"), TimetableStationOption("kinshicho", "錦糸町", "JB22"),
        TimetableStationOption("kameido", "亀戸", "JB23"), TimetableStationOption("hirai", "平井", "JB24"),
        TimetableStationOption("shinkoiwa", "新小岩", "JB25"), TimetableStationOption("koiwa", "小岩", "JB26"),
        TimetableStationOption("ichikawa", "市川", "JB27"), TimetableStationOption("motoyawata", "本八幡", "JB28"),
        TimetableStationOption("shimousanakayama", "下総中山", "JB29"), TimetableStationOption("nishifunabashi", "西船橋", "JB30"),
        TimetableStationOption("funabashi", "船橋", "JB31"), TimetableStationOption("higashifunabashi", "東船橋", "JB32"),
        TimetableStationOption("tsudanuma", "津田沼", "JB33"), TimetableStationOption("makuharihongo", "幕張本郷", "JB34"),
        TimetableStationOption("makuhari", "幕張", "JB35"), TimetableStationOption("shinkemigawa", "新検見川", "JB36"),
        TimetableStationOption("inage", "稲毛", "JB37"), TimetableStationOption("nishichiba", "西千葉", "JB38"),
        TimetableStationOption("chiba", "千葉", "JB39")
    )
    LineFilter.CHUO_MAIN -> listOf(
        TimetableStationOption("shinjuku", "新宿", "JC05"), TimetableStationOption("tachikawa", "立川", "JC19"),
        TimetableStationOption("hino", "日野", "JC20"), TimetableStationOption("toyoda", "豊田", "JC22"),
        TimetableStationOption("hachioji", "八王子", "JC24"), TimetableStationOption("nishihachioji", "西八王子", "JC25"),
        TimetableStationOption("takao", "高尾", "JC26"), TimetableStationOption("sagamiko", "相模湖"),
        TimetableStationOption("fujino", "藤野"), TimetableStationOption("uenohara", "上野原"),
        TimetableStationOption("shiotsu", "四方津"), TimetableStationOption("yanagawa", "梁川"),
        TimetableStationOption("torisawa", "鳥沢"), TimetableStationOption("otsuki", "大月"),
        TimetableStationOption("kofu", "甲府"), TimetableStationOption("matsumoto", "松本")
    )
    LineFilter.CHUO_RAPID -> listOf(
        TimetableStationOption("tokyo", "東京", "JC01"), TimetableStationOption("kanda", "神田", "JC02"),
        TimetableStationOption("ochanomizu", "御茶ノ水", "JC03"), TimetableStationOption("yotsuya", "四ツ谷", "JC04"),
        TimetableStationOption("shinjuku", "新宿", "JC05"), TimetableStationOption("nakano", "中野", "JC06"),
        TimetableStationOption("koenji", "高円寺", "JC07"), TimetableStationOption("asagaya", "阿佐ケ谷", "JC08"),
        TimetableStationOption("ogikubo", "荻窪", "JC09"), TimetableStationOption("nishiogikubo", "西荻窪", "JC10"),
        TimetableStationOption("kichijoji", "吉祥寺", "JC11"), TimetableStationOption("mitaka", "三鷹", "JC12"),
        TimetableStationOption("musashisakai", "武蔵境", "JC13"), TimetableStationOption("higashikoganei", "東小金井", "JC14"),
        TimetableStationOption("musashikoganei", "武蔵小金井", "JC15"), TimetableStationOption("kokubunji", "国分寺", "JC16"),
        TimetableStationOption("nishikokubunji", "西国分寺", "JC17"), TimetableStationOption("kunitachi", "国立", "JC18"),
        TimetableStationOption("tachikawa", "立川", "JC19"), TimetableStationOption("hino", "日野", "JC20"),
        TimetableStationOption("toyoda", "豊田", "JC22"), TimetableStationOption("hachioji", "八王子", "JC24"),
        TimetableStationOption("nishihachioji", "西八王子", "JC25"), TimetableStationOption("takao", "高尾", "JC26")
    )
}

private fun scheduleSortMinutes(hour: Int, minute: Int): Int = (if (hour < 4) hour + 24 else hour) * 60 + minute

private fun buildStationTimetableEntries(
    trains: List<TrainUiItem>,
    timetablesMap: Map<String, List<StationStopUi>>,
    stationKey: String,
    inboundSelected: Boolean,
    dayKind: DayKind,
    timetableEntries: Map<String, TimetableEntryData>,
    selectedLine: LineFilter
): Map<Int, List<StationTimetableEntry>> {
    val targetKey = canonicalStationKey(stationKey)
    if (targetKey.isEmpty()) return emptyMap()
    val liveByExactNumber = trains.filter { isAllowedForSelectedLine(it, selectedLine) }
        .associateBy { normalizeExactTrainNumber(it.trainNumber) }
    val sourceEntries = if (timetableEntries.isNotEmpty()) {
        timetableEntries.values.distinctBy { it.entryKey }.filter { it.stops.isNotEmpty() && (it.dayKind == null || it.dayKind == dayKind) }
    } else {
        timetablesMap.map { (k, stops) ->
            TimetableEntryData(k, normalizeExactTrainNumber(k), "", stops, dayKind = dayKind)
        }
    }

    val entries = mutableListOf<StationTimetableEntry>()
    val seen = mutableSetOf<String>()

    for (entryMeta in sourceEntries) {
        val exactNo = normalizeExactTrainNumber(entryMeta.trainNumber.ifEmpty { entryMeta.entryKey })
        val isIn = if (entryMeta.railDirection.isNotBlank()) isInboundDirection(entryMeta.railDirection) else inboundSelected
        if (isIn != inboundSelected) continue

        val baseStops = if (entryMeta.isThroughStitched) entryMeta.stops else deduplicateStopsOnSameRun(entryMeta.stops, dayKind)
        val matched = baseStops.firstOrNull { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == targetKey } ?: continue
        val rawTime = (matched.scheduledDep ?: matched.scheduledArr ?: "").trim()
        val match = Regex("""^(\d{1,2}):(\d{2})""").find(rawTime) ?: continue
        val hour = match.groupValues[1].toInt()
        val minuteText = match.groupValues[2]
        val minute = minuteText.toInt()
        if (!seen.add("$exactNo@$targetKey@$hour:$minuteText")) continue

        val liveTrain = liveByExactNumber[exactNo]
        val liveAtKeys = liveTrain?.stops?.filter { it.isAtStation }?.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }?.toSet().orEmpty()
        val liveMarkerBeforeKeys = liveTrain?.stops?.filter { it.hasMarkerBefore }?.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }?.toSet().orEmpty()
        val mergedStops = if (liveTrain != null && liveTrain.stops.isNotEmpty()) {
            val destKey = canonicalStationKey(entryMeta.destination ?: baseStops.last().stationName)
            mergeMatchingTrainStops(baseStops, deduplicateStopsOnSameRun(liveTrain.stops, dayKind), destKey)
        } else {
            baseStops
        }
        val stopsWithPresence = if (liveAtKeys.isNotEmpty() || liveMarkerBeforeKeys.isNotEmpty()) {
            mergedStops.map { st ->
                val k = canonicalStationKey(st.stationKey.ifBlank { st.stationName })
                st.copy(
                    isAtStation = st.isAtStation || (k.isNotEmpty() && k in liveAtKeys),
                    hasMarkerBefore = st.hasMarkerBefore || (k.isNotEmpty() && k in liveMarkerBeforeKeys)
                )
            }
        } else {
            mergedStops
        }

        val effectiveDest = entryMeta.destination?.let { toDisplayStationName(it) }?.takeIf { it.isNotEmpty() }
            ?: toDisplayStationName(stopsWithPresence.last().stationName)
        val effectiveType = entryMeta.trainType?.takeIf { it.isNotBlank() }?.let { inferTrainTypeFromContext(it) }
            ?: liveTrain?.trainType?.let { inferTrainTypeFromContext(it) }
            ?: "各駅停車"
        val isExtra = isExtraTrainNumber(exactNo) || liveTrain?.status == OperationStatus.EXTRA_TRAIN.label
        val delayMin = if (liveTrain?.status == "運休") 0 else (liveTrain?.delayMinutes ?: 0)
        val isDelayed = !isExtra && (delayMin > 0 || liveTrain?.status == "遅延")

        val item = liveTrain?.copy(
            trainType = effectiveType,
            destination = liveTrain.destination.ifBlank { effectiveDest },
            originStationKey = liveTrain.originStationKey.ifBlank { stopsWithPresence.first().stationKey },
            fromStation = liveTrain.fromStation.ifBlank { stopsWithPresence.first().stationName },
            toStation = liveTrain.toStation.ifBlank { stopsWithPresence.last().stationName },
            railway = liveTrain.railway.ifEmpty { entryMeta.railway },
            status = if (isExtra) OperationStatus.EXTRA_TRAIN.label else liveTrain.status,
            stops = stopsWithPresence
        ) ?: TrainUiItem(
            exactNo, effectiveType, effectiveDest, effectiveDest, false, stopsWithPresence.last().stationKey,
            stopsWithPresence.first().stationKey, stopsWithPresence.first().stationName, stopsWithPresence.last().stationName,
            "", if (inboundSelected) "Inbound" else "Outbound", null,
            if (isExtra) OperationStatus.EXTRA_TRAIN.label else "平常運転",
            entryMeta.railway, "", dayKind, stopsWithPresence
        )

        entries.add(StationTimetableEntry(hour, minuteText, scheduleSortMinutes(hour, minute), item, isDelayed, false))
        if (isDelayed && delayMin > 0) {
            val total = ((hour * 60 + minute + delayMin) % 1440 + 1440) % 1440
            val adjH = total / 60
            val adjM = total % 60
            entries.add(StationTimetableEntry(adjH, String.format(Locale.US, "%02d", adjM), scheduleSortMinutes(adjH, adjM), item, false, true))
        }
    }
    return entries.sortedBy { it.sortMinutes }.groupBy { it.hour }.toSortedMap(compareBy { if (it < 4) it + 24 else it })
}

private fun parseOperationInfoMap(rootJson: JSONObject): Map<LineFilter, OperationInfoUi> {
    val result = mutableMapOf<LineFilter, OperationInfoUi>()
    val infoObj = rootJson.optJSONObject("lineOperationInfo") ?: rootJson.optJSONObject("odpt:lineOperationInfo") ?: return result
    val keys = infoObj.keys()
    while (keys.hasNext()) {
        val id = keys.next()
        val lf = mapRailwayIdToLineFilter(id) ?: continue
        val item = infoObj.optJSONObject(id) ?: continue
        result[lf] = OperationInfoUi(
            item.optString("status", "平常運転").trim().ifEmpty { "平常運転" },
            item.optString("text", "").trim(),
            item.optBoolean("isSuspended", false)
        )
    }
    return result
}

private fun extractFirstNonBlankString(obj: JSONObject, vararg keys: String): String? {
    for (k in keys) {
        when (val rawVal = obj.opt(k)) {
            is String -> rawVal.trim().takeIf { it.isNotEmpty() && !it.equals("null", true) }?.let { return it }
            is JSONArray -> for (i in 0 until rawVal.length()) {
                val s = rawVal.optString(i, "").trim()
                if (s.isNotEmpty() && !s.equals("null", true)) return s
            }
            is JSONObject -> extractFirstNonBlankString(rawVal, "ja", "title", "name", "value")?.let { return it }
        }
    }
    return null
}

private fun extractTrainTypeRaw(obj: JSONObject): String? =
    extractFirstNonBlankString(obj, "odpt:trainType", "trainType", "trainTypeName", "type")

private fun parseStopsFromArray(stopsArr: JSONArray?, targetDayKind: DayKind): List<StationStopUi> {
    if (stopsArr == null) return emptyList()
    val list = mutableListOf<StationStopUi>()
    for (i in 0 until stopsArr.length()) {
        val sObj = stopsArr.optJSONObject(i) ?: continue
        val rawStation = extractFirstNonBlankString(sObj, "station", "stationName", "odpt:station").orEmpty()
        if (rawStation.isEmpty()) continue
        list.add(
            StationStopUi(
                extractFirstNonBlankString(sObj, "stationKey").orEmpty().ifEmpty { extractStationKey(rawStation) },
                toDisplayStationName(extractFirstNonBlankString(sObj, "stationName").orEmpty().ifEmpty { rawStation }),
                extractFirstNonBlankString(sObj, "scheduledArr", "arrivalTime", "odpt:arrivalTime"),
                extractFirstNonBlankString(sObj, "scheduledDep", "departureTime", "odpt:departureTime"),
                extractFirstNonBlankString(sObj, "estimatedArr", "estimatedArrivalTime"),
                extractFirstNonBlankString(sObj, "estimatedDep", "estimatedDepartureTime"),
                sObj.optBoolean("isPassing", false),
                sObj.optBoolean("hasMarkerBefore", false),
                sObj.optBoolean("isAtStation", false),
                extractFirstNonBlankString(sObj, "throughLineLabel", "throughLine")
            )
        )
    }
    return deduplicateStopsOnSameRun(list, targetDayKind)
}

private fun extractTrainNumberToken(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val afterSep = trimmed.substringAfterLast("::").substringAfterLast(":")
    return Regex("""0*([0-9]{1,4}[A-Za-z]{1,3})""").find(afterSep)?.groupValues?.get(1) ?: afterSep.substringAfterLast('.')
}

private fun parseTrainTimetablesMap(
    rootJson: JSONObject,
    targetDayKind: DayKind,
    outEntries: MutableMap<String, TimetableEntryData>
): Map<String, List<StationStopUi>> {
    val result = mutableMapOf<String, List<StationStopUi>>()
    val ttObj = rootJson.optJSONObject("trainTimetables") ?: rootJson.optJSONObject("odpt:trainTimetables") ?: return result
    val keys = ttObj.keys()
    while (keys.hasNext()) {
        val mapKey = keys.next()
        val entry = ttObj.optJSONObject(mapKey) ?: continue
        val entryDayKind = detectDayKindFromText(entry.optString("calendar", "")) ?: detectDayKindFromText(mapKey)
        if (entryDayKind != null && entryDayKind != targetDayKind) continue
        val rawNo = extractFirstNonBlankString(entry, "trainNumber", "odpt:trainNumber").orEmpty()
        val trainNumber = extractTrainNumberToken(rawNo).ifEmpty { extractTrainNumberToken(mapKey) }
        val railway = extractFirstNonBlankString(entry, "railway", "odpt:railway").orEmpty()
        if (isUnrelatedForeignRailwayKey(railway, mapKey)) continue
        val stops = parseStopsFromArray(entry.optJSONArray("stops") ?: entry.optJSONArray("odpt:trainTimetableObject"), targetDayKind)
        if (stops.isEmpty()) continue
        val data = TimetableEntryData(
            mapKey, trainNumber, extractFirstNonBlankString(entry, "railDirection", "odpt:railDirection").orEmpty(),
            stops, extractTrainTypeRaw(entry), extractDestinationString(entry), entryDayKind, railway
        )
        outEntries[mapKey] = data
        val exactNo = normalizeExactTrainNumber(trainNumber)
        if (exactNo.isNotEmpty()) {
            result[exactNo] = stops
            outEntries[exactNo] = data
            if (railway.isNotEmpty()) {
                result["$railway::$exactNo"] = stops
                outEntries["$railway::$exactNo"] = data
            }
        }
    }
    return result
}

private fun matchStopsByTrainNumber(timetablesMap: Map<String, List<StationStopUi>>, railway: String, trainNumber: String): List<StationStopUi> {
    val exactNo = normalizeExactTrainNumber(trainNumber)
    if (railway.isNotEmpty()) timetablesMap["$railway::$exactNo"]?.let { return it }
    timetablesMap[exactNo]?.let { return it }
    return timetablesMap.entries.firstOrNull { (k, v) -> v.isNotEmpty() && isExactSameTrainNumber(k, exactNo) }?.value.orEmpty()
}

private suspend fun fetchTrainsForLineFromWorker(
    context: Context,
    baseUrl: String,
    lineFilter: LineFilter,
    targetDayKind: DayKind = currentDayKind(),
    forceTimetableReload: Boolean = false
): FetchResult? = withContext(Dispatchers.IO) {
    val railwayIds = lineFilter.requestRailwayIds()
    val cacheKey = "${lineFilter.name}|${railwayIds.joinToString(",")}"
    val opDayKey = currentOperationDayKey()
    val cachedBundle = if (!forceTimetableReload) loadMemoryTimetable(cacheKey, targetDayKind, opDayKey) else null
    val needTimetableFromNet = cachedBundle?.trainTimetables.isNullOrEmpty()
    val urlString = buildRailwaysUrl(baseUrl, railwayIds, targetDayKind, needTimetableFromNet)
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 10000
        }
        if (conn.responseCode !in 200..299) return@withContext null
        val root = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val parsedEntries = mutableMapOf<String, TimetableEntryData>()
        val parsedTimetables = parseTrainTimetablesMap(root, targetDayKind, parsedEntries)
        val mergedRawEntries = LinkedHashMap<String, TimetableEntryData>().apply {
            putAll(cachedBundle?.timetableEntries.orEmpty())
            putAll(parsedEntries)
        }
        val rawEntries = mergedRawEntries.ifEmpty { cachedBundle?.timetableEntries.orEmpty() }
        val effectiveEntries: Map<String, TimetableEntryData>
        val throughApplied: Boolean
        if (cachedBundle?.throughApplied == true && parsedEntries.isEmpty()) {
            effectiveEntries = rawEntries
            throughApplied = true
        } else {
            val dailyCached = if (!forceTimetableReload) loadDailyThroughTimetableCache(context, cacheKey, targetDayKind, opDayKey) else emptyMap()
            if (dailyCached.isNotEmpty()) {
                val merged = LinkedHashMap<String, TimetableEntryData>(rawEntries.size + dailyCached.size)
                merged.putAll(rawEntries)
                for ((k, v) in dailyCached) merged[k] = v
                effectiveEntries = merged
                throughApplied = true
            } else {
                val stitchedEntries = applyDailyThroughStitchingToEntries(rawEntries, targetDayKind)
                saveDailyThroughTimetableCache(context, cacheKey, targetDayKind, opDayKey, stitchedEntries)
                effectiveEntries = stitchedEntries
                throughApplied = true
            }
        }

        val timetablesMap = buildMap<String, List<StationStopUi>> {
            putAll(parsedTimetables.ifEmpty { cachedBundle?.trainTimetables.orEmpty() })
            for ((k, e) in effectiveEntries) {
                if (e.isThroughStitched && e.stops.isNotEmpty()) put(k, e.stops)
            }
        }

        val opInfoByLine = parseOperationInfoMap(root)
        val trainsArr = root.optJSONArray("trains") ?: root.optJSONArray("odpt:trains") ?: JSONArray()
        val initialTrains = mutableListOf<TrainUiItem>()
        for (i in 0 until trainsArr.length()) {
            val tObj = trainsArr.optJSONObject(i) ?: continue
            val rawTrainNo = extractFirstNonBlankString(tObj, "trainNumber", "odpt:trainNumber").orEmpty()
            val trainNumber = extractTrainNumberToken(rawTrainNo).ifEmpty { rawTrainNo }
            if (trainNumber.isEmpty()) continue
            val railway = extractFirstNonBlankString(tObj, "railway", "odpt:railway").orEmpty()
            val railwayLabel = extractFirstNonBlankString(tObj, "railwayLabel").orEmpty()
            if (isUnrelatedForeignRailwayKey(railway, railwayLabel)) continue
            val exactNo = normalizeExactTrainNumber(trainNumber)
            val ttMeta = effectiveEntries["$railway::$exactNo"] ?: effectiveEntries[exactNo]
            val rawDest = extractDestinationString(tObj)
            val destination = toDisplayStationName(rawDest.ifEmpty { ttMeta?.destination.orEmpty() })
            val scheduledDestRaw = extractFirstNonBlankString(tObj, "scheduledDestination").orEmpty()
                .ifEmpty { ttMeta?.destination ?: matchStopsByTrainNumber(timetablesMap, railway, trainNumber).lastOrNull()?.stationName.orEmpty() }
            val scheduledDest = toDisplayStationName(scheduledDestRaw)
            val isDestChanged = tObj.optBoolean("isDestinationChanged", false) ||
                    (cleanStationToken(destination).replace("ヶ", "ケ").isNotEmpty() &&
                            cleanStationToken(scheduledDest).replace("ヶ", "ケ").isNotEmpty() &&
                            cleanStationToken(destination).replace("ヶ", "ケ") != cleanStationToken(scheduledDest).replace("ヶ", "ケ"))
            val fromStation = extractFirstNonBlankString(tObj, "fromStation", "odpt:fromStation").orEmpty()
            val toStation = extractFirstNonBlankString(tObj, "toStation", "odpt:toStation").orEmpty()
            val rawCurrentLocation = extractFirstNonBlankString(tObj, "currentLocation").orEmpty().ifEmpty {
                val f = toDisplayStationName(fromStation)
                val t = toDisplayStationName(toStation)
                if (f.isNotEmpty() && t.isNotEmpty()) "$f→$t" else ""
            }
            val currentLocation = splitLocationStations(rawCurrentLocation).joinToString("→") { part ->
                toDisplayStationName(part).ifBlank { part }
            }
            val railDirection = extractFirstNonBlankString(tObj, "railDirection", "odpt:railDirection").orEmpty()
            val delayMinutes = if (tObj.isNull("delayMinutes")) null else tObj.optInt("delayMinutes", 0)
            val rawStatus = extractFirstNonBlankString(tObj, "status").orEmpty().ifEmpty { "平常運転" }
            val effectiveRawStatus = if (isDestChanged && !rawStatus.contains("運休")) "行先変更" else rawStatus
            val resolvedStops = matchStopsByTrainNumber(timetablesMap, railway, trainNumber).ifEmpty { parseStopsFromArray(tObj.optJSONArray("stops"), targetDayKind) }
            val trainType = inferTrainTypeFromContext(extractTrainTypeRaw(tObj) ?: ttMeta?.trainType)
            initialTrains.add(
                TrainUiItem(
                    trainNumber, trainType, destination, scheduledDest, isDestChanged,
                    extractFirstNonBlankString(tObj, "destinationKey").orEmpty().ifEmpty { rawDest },
                    extractFirstNonBlankString(tObj, "originStationKey", "originStation").orEmpty(),
                    fromStation, toStation, currentLocation, railDirection, delayMinutes, effectiveRawStatus,
                    railway, railwayLabel, targetDayKind, resolvedStops
                )
            )
        }
        val stitchedTrains = stitchThroughTrainItems(initialTrains, timetablesMap, effectiveEntries)
        val finalTrains = stitchedTrains.map { item ->
            val lineSuspended = opInfoByLine[resolveLineFilter(item)]?.isSuspendedFlag == true
            val preventSuspension = !lineSuspended && shouldPreventFalseSuspension(
                item.status, item.railway, item.fromStation, item.toStation, item.currentLocation, item.destination, item.destinationKey, item.stops
            )
            item.copy(status = normalizeTrainStatus(item.status, item.delayMinutes, preventSuspension, item.trainNumber))
        }
        if (timetablesMap.isNotEmpty()) saveMemoryTimetable(cacheKey, targetDayKind, opDayKey, timetablesMap, effectiveEntries, throughApplied)
        FetchResult(finalTrains, opInfoByLine, timetablesMap, effectiveEntries, !needTimetableFromNet)
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

@Composable
fun LineNumberBadge(code: String, bgColor: Color, textColor: Color = Color.White) {
    Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(bgColor).padding(horizontal = 6.dp, vertical = 2.dp), contentAlignment = Alignment.Center) {
        Text(code, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun TrainTypeBadge(typeLabel: String) {
    val label = normalizeTrainTypeLabel(typeLabel)
    val bg = resolveTrainTypeBadgeColor(label)
    val border = if (label == "各駅停車") Modifier.border(1.dp, Color(0xFF7A7A86), RoundedCornerShape(5.dp)) else Modifier
    Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(bg).then(border).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TrainStatusCard(item: TrainUiItem, onClick: () -> Unit) {
    val lineFilter = resolveLineFilter(item)
    val isInbound = isInboundDirection(item.railDirection)
    val isExtra = isExtraTrainNumber(item.trainNumber) || item.status == OperationStatus.EXTRA_TRAIN.label
    val statusText = if (isExtra) OperationStatus.EXTRA_TRAIN.label else item.status
    val statusColor = when {
        isExtra -> Color(OperationStatus.EXTRA_TRAIN.colorHex)
        statusText == "行先変更" -> Color(0xFFE05A2B)
        statusText == "運休" -> Color(0xFFD62828)
        statusText == "遅延" -> Color(0xFFD92626)
        else -> Color(0xFF1F7A3E)
    }
    val delayStyle = resolveDelayBadgeStyle(statusText, item.delayMinutes, isExtra)
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF1E1E23))
            .border(1.dp, lineFilter.lineColor.copy(alpha = 0.85f), RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(statusColor).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text(statusText, color = if (isExtra) Color(0xFF0C1924) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(if (isInbound) Color(0xFF1E63B8) else Color(0xFF1F7A3E)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text(if (isInbound) "上り" else "下り", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(lineFilter.label, color = Color(0xFFCCCCCC), fontSize = 13.sp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.trainNumber, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            TrainTypeBadge(item.trainType)
            Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(delayStyle.bgColor).padding(horizontal = 7.dp, vertical = 2.dp)) {
                Text(delayStyle.text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text("${item.destination.ifBlank { "行先不明" }}行", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (item.currentLocation.isNotBlank()) Text("現在地: ${item.currentLocation}", color = Color(0xFFE0E0E0), fontSize = 13.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableLegendBar(isInbound: Boolean) {
    val typeLegend = listOf(
        "各駅停車" to "[各]", "中央特快" to "[中]", "青梅特快" to "[青]",
        "通勤快速" to "[通]", "特急" to "[特]", "ホリデー快速" to "[ホ]", "特別快速" to "[速]"
    )
    val destLegend = if (isInbound) {
        listOf("東京" to "無印", "新宿" to "新", "中野" to "中", "三鷹" to "三", "武蔵小金井" to "小", "立川" to "立", "高尾" to "高")
    } else {
        listOf(
            "武蔵小金井" to "小", "国分寺" to "国", "立川" to "立", "豊田" to "豊", "八王子" to "八",
            "高尾" to "無印", "大月" to "大", "河口湖" to "河", "拝島" to "拝", "河辺" to "辺", "青梅" to "青", "御嶽" to "御", "奥多摩" to "奥", "武蔵五日市" to "五"
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0xFF1D1D22))
            .border(1.dp, Color(0xFF34343D), RoundedCornerShape(6.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("種別:", color = Color(0xFFCCCCCC), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterVertically))
            typeLegend.forEach { (label, mark) ->
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFF26262C))
                        .border(1.dp, Color(0xFF454550), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(if (label == "通勤快速") "$mark 通勤快速/特快" else "$mark$label", color = Color(0xFFE0E0E8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text("快速=無印", color = Color(0xFFFF7A3D), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterVertically))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("行先:", color = Color(0xFFCCCCCC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            destLegend.forEach { (station, mark) ->
                Text(if (mark == "無印") "$station(無印)" else "$mark=$station", color = Color(0xFFE0E0E8), fontSize = 11.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("遅延:", color = Color(0xFFCCCCCC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Box(modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(Color(0x45E5485D)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text("薄赤背景=遅延反映時刻", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text("打消し=定刻元", color = Color(0xFF8E8E98), fontSize = 11.sp, textDecoration = TextDecoration.LineThrough)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StationTimetableView(
    trains: List<TrainUiItem>,
    timetablesMap: Map<String, List<StationStopUi>>,
    timetableEntries: Map<String, TimetableEntryData>,
    selectedLine: LineFilter,
    dayKind: DayKind,
    updatedLabel: String,
    onSelectTrain: (TrainUiItem) -> Unit
) {
    val stations = remember(selectedLine) { buildTimetableStationsForLine(selectedLine) }
    val selectedStationState = remember(selectedLine) { mutableStateOf<TimetableStationOption?>(null) }
    val isInboundState = remember { mutableStateOf(false) }

    val selectedStation = selectedStationState.value
    val isInbound = isInboundState.value

    if (selectedStation == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF141416))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text("更新時刻:$updatedLabel", color = Color(0xFFCCCCCC), fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(stations.chunked(2)) { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (st in pair) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF2B2B2E))
                                    .border(1.dp, Color(0xFF4A4A50), RoundedCornerShape(6.dp))
                                    .clickable { selectedStationState.value = st }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.stationName, color = Color.White, fontSize = 15.sp)
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    } else {
        val byHour = remember(trains, timetablesMap, timetableEntries, selectedStation, isInbound, dayKind, selectedLine) {
            runCatching {
                buildStationTimetableEntries(trains, timetablesMap, selectedStation.stationKey, isInbound, dayKind, timetableEntries, selectedLine)
            }.getOrDefault(emptyMap())
        }
        val hourList = remember(byHour) { byHour.entries.map { it.key to it.value } }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF141416))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(selectedLine.lineColor)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("← 駅一覧", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { selectedStationState.value = null })
                Text(selectedStation.stationName, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(48.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (!isInbound) Color(0xFF1E63B8) else Color(0xFF4A4A4F))
                        .clickable { isInboundState.value = false }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("下り", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isInbound) Color(0xFF1E63B8) else Color(0xFF4A4A4F))
                        .clickable { isInboundState.value = true }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("上り", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            TimetableLegendBar(isInbound = isInbound)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text("更新時刻:$updatedLabel", color = Color(0xFFCCCCCC), fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (hourList.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("この駅の時刻表データはありません。", color = Color(0xFF9E9EA8), fontSize = 14.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    items(hourList, key = { "h_${it.first}" }) { (hour, hourEntries) ->
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0xFF202023)).padding(10.dp)) {
                            Text("${hour}時", color = Color(0xFF4FC3F7), fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (entry in hourEntries) {
                                    val isDelayedLive = (entry.train.delayMinutes ?: 0) > 0 || entry.train.status == "遅延"
                                    val cellBg = when {
                                        entry.isDelayedAdjusted -> Color(0x45E5485D)
                                        isDelayedLive -> Color(0x30FF9800)
                                        else -> Color.Transparent
                                    }
                                    val color = if (entry.isDelayedOriginal) Color(0xFF8E8E98) else resolveTrainTypeTextColor(entry.train.trainType)
                                    val annotation = resolveTimetableTopAnnotation(entry.train, isInbound)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(38.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(cellBg)
                                            .clickable { onSelectTrain(entry.train) }
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Box(modifier = Modifier.height(15.dp), contentAlignment = Alignment.Center) {
                                            if (annotation != null) {
                                                Text(annotation, color = if (cellBg != Color.Transparent) Color.White else color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                            }
                                        }
                                        Text(
                                            text = entry.minuteText,
                                            color = color,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Center,
                                            textDecoration = if (entry.isDelayedOriginal) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LineNotifySection(lineFilter: LineFilter, setting: LineNotifySetting, onUpdateSetting: (LineNotifySetting) -> Unit) {
    val thresholdState = remember(lineFilter, setting.delayThresholdMinutes) { mutableStateOf(setting.delayThresholdMinutes.toString()) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF25252B)).padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LineNumberBadge(lineFilter.badgeCode, lineFilter.badgeColor, lineFilter.badgeTextColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text(lineFilter.label, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Checkbox(checked = setting.allEnabled, onCheckedChange = { onUpdateSetting(setting.withAllEnabled(it)) }, colors = CheckboxDefaults.colors(checkedColor = Color(0xFFE85A1B)))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = setting.notifySuspended, onCheckedChange = { onUpdateSetting(setting.copy(notifySuspended = it)) })
            Text("運休", color = Color.White, fontSize = 13.sp)
            Checkbox(checked = setting.notifyDestChanged, onCheckedChange = { onUpdateSetting(setting.copy(notifyDestChanged = it)) })
            Text("行先変更", color = Color.White, fontSize = 13.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = setting.notifyDelay, onCheckedChange = { onUpdateSetting(setting.copy(notifyDelay = it)) })
            Text("遅延", color = Color.White, fontSize = 13.sp)
            Spacer(modifier = Modifier.width(6.dp))
            BasicTextField(
                value = thresholdState.value,
                onValueChange = { input ->
                    val digits = input.filter { it.isDigit() }.take(3)
                    thresholdState.value = digits
                    digits.toIntOrNull()?.let { if (it >= 1) onUpdateSetting(setting.copy(delayThresholdMinutes = it.coerceIn(1, 240))) }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Color(0xFFE85A1B)),
                modifier = Modifier.width(44.dp).background(Color(0xFF18181C), RoundedCornerShape(4.dp)).padding(4.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("分以上", color = Color(0xFFCCCCCC), fontSize = 13.sp)
        }
    }
}

@Composable
private fun DrawerSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    badgeText: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF24242A))
            .border(1.dp, Color(0xFF383842), RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Color(0xFFE5E5EC), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (badgeText != null) {
                Text(badgeText, color = Color(0xFF9E9EA8), fontSize = 11.sp)
            }
        }
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = Color(0xFFD0D0DC),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DirectionSectionHeader(title: String, count: Int, badgeColor: Color, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0xFF202026))
            .border(1.dp, Color(0xFF34343D), RoundedCornerShape(6.dp)).clickable(onClick = onToggle).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(badgeColor))
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${count}本", color = Color(0xFFB8B8C2), fontSize = 12.sp)
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFFD0D0DC), modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainMonitorScreen(defaultTitle: String, apiBaseUrl: String) {
    val showOtherPageState = remember { mutableStateOf(false) }
    if (showOtherPageState.value) {
        OtherInfoScreen(onBack = { showOtherPageState.value = false })
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val dayKind = remember { currentDayKind() }
    val trainsState = remember { mutableStateOf<List<TrainUiItem>>(emptyList()) }
    val timetablesMapState = remember { mutableStateOf(mapOf<String, List<StationStopUi>>()) }
    val timetableEntriesState = remember { mutableStateOf(mapOf<String, TimetableEntryData>()) }
    val operationInfoState = remember { mutableStateOf(mapOf<LineFilter, OperationInfoUi>()) }
    val activeTabState = remember { mutableStateOf(MainViewTab.OPERATION) }
    val selectedLineState = remember { mutableStateOf(LineFilter.CHUO_RAPID) }
    val selectedStatusState = remember { mutableStateOf(StatusFilter.ALL) }
    val queryState = remember { mutableStateOf("") }
    val selectedTrainState = remember { mutableStateOf<TrainUiItem?>(null) }
    val updatedLabelState = remember { mutableStateOf(nowFormatted()) }
    val isLoadingState = remember { mutableStateOf(false) }
    val isOfflineState = remember { mutableStateOf(false) }
    val notifyConfigsState = remember { mutableStateOf(loadLineNotifyConfigs(context)) }
    val showNoticesDialogState = remember { mutableStateOf(false) }
    val inboundExpandedState = remember { mutableStateOf(true) }
    val outboundExpandedState = remember { mutableStateOf(true) }
    val lineSelectExpandedState = remember {
        mutableStateOf(loadDrawerExpandedState(context, PREF_DRAWER_LINE_EXPANDED, true))
    }
    val notifySectionExpandedState = remember {
        mutableStateOf(loadDrawerExpandedState(context, PREF_DRAWER_NOTIFY_EXPANDED, true))
    }

    val selectedLine = selectedLineState.value
    val selectedStatus = selectedStatusState.value
    val trains = trainsState.value
    val filteredTrains = remember(trains, selectedLine, selectedStatus, queryState.value, dayKind) {
        val q = queryState.value.trim()
        trains.filter { item ->
            if (!isAllowedForSelectedLine(item, selectedLine)) return@filter false
            val delayVal = item.delayMinutes ?: 0
            val statusOk = when (selectedStatus) {
                StatusFilter.ALL -> true
                StatusFilter.DELAYED -> delayVal > 0 || item.status == "遅延"
                StatusFilter.DEST_CHANGED -> item.isDestinationChanged || item.status == "行先変更"
                StatusFilter.NORMAL -> item.status == "平常運転" && delayVal == 0
            }
            statusOk && (q.isEmpty() || item.trainNumber.contains(q, true))
        }
    }
    val inboundTrains = remember(filteredTrains) { filteredTrains.filter { isInboundDirection(it.railDirection) } }
    val outboundTrains = remember(filteredTrains) { filteredTrains.filterNot { isInboundDirection(it.railDirection) } }

    fun refreshTrains(forceTimetableReload: Boolean = false) {
        scope.launch {
            isLoadingState.value = true
            val result = fetchTrainsForLineFromWorker(context, apiBaseUrl, selectedLine, dayKind, forceTimetableReload)
            if (result != null) {
                trainsState.value = result.trains
                dispatchLocalAlertsIfNeeded(context, result.trains, notifyConfigsState.value)
                timetablesMapState.value = result.timetablesMap
                timetableEntriesState.value = result.timetableEntries
                operationInfoState.value = result.operationInfoByLine
                isOfflineState.value = false
                updatedLabelState.value = nowFormatted()
            } else {
                isOfflineState.value = true
            }
            isLoadingState.value = false
        }
    }

    LaunchedEffect(apiBaseUrl, selectedLine, dayKind) { refreshTrains(false) }

    val notices = remember(operationInfoState.value, selectedLine) {
        val op = operationInfoState.value[selectedLine]
        if (op == null || (!op.isSuspendedFlag && op.text.isBlank() && op.status == "平常運転")) listOf(LineOperationNotice("平常運転", "平常運転"))
        else listOf(LineOperationNotice(if (op.isSuspendedFlag) "運転見合わせ" else op.status, op.text.ifBlank { op.status }))
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Color(0xFF1C1C20), modifier = Modifier.width(296.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    DrawerSectionHeader(
                        title = "路線選択",
                        expanded = lineSelectExpandedState.value,
                        onToggle = {
                            val next = !lineSelectExpandedState.value
                            lineSelectExpandedState.value = next
                            saveDrawerExpandedState(context, PREF_DRAWER_LINE_EXPANDED, next)
                        },
                        badgeText = selectedLine.label
                    )
                    if (lineSelectExpandedState.value) {
                        LineFilter.entries.forEach { lf ->
                            val isSelected = lf == selectedLine
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0xFF2E2E38) else Color.Transparent)
                                    .clickable {
                                        selectedLineState.value = lf
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LineNumberBadge(lf.badgeCode, lf.badgeColor, lf.badgeTextColor)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    lf.label,
                                    color = if (isSelected) Color.White else Color(0xFFD4D4DC),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFF33333A), modifier = Modifier.padding(vertical = 6.dp))

                    DrawerSectionHeader(
                        title = "遅延・通知設定",
                        expanded = notifySectionExpandedState.value,
                        onToggle = {
                            val next = !notifySectionExpandedState.value
                            notifySectionExpandedState.value = next
                            saveDrawerExpandedState(context, PREF_DRAWER_NOTIFY_EXPANDED, next)
                        }
                    )
                    if (notifySectionExpandedState.value) {
                        NOTIFIABLE_LINES.forEach { lf ->
                            val cfg = notifyConfigsState.value[lf] ?: LineNotifySetting()
                            LineNotifySection(lf, cfg) { updated ->
                                val next = notifyConfigsState.value.toMutableMap().apply { put(lf, updated) }
                                notifyConfigsState.value = next
                                saveLineNotifyConfigs(context, next)
                                syncTopicSubscriptions(next)
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFF33333A), modifier = Modifier.padding(vertical = 6.dp))

                    // 「その他」はこれ1つだけ残す
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF24242A))
                            .border(1.dp, Color(0xFF383842), RoundedCornerShape(8.dp))
                            .clickable {
                                scope.launch { drawerState.close() }
                                showOtherPageState.value = true
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("その他", color = Color(0xFFE5E5EC), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("ODPTライセンス・注意書きを開く", color = Color(0xFF9E9EA8), fontSize = 11.sp)
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFFD0D0DC),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                }
            }
        }
    ) {
        Scaffold(
            containerColor = Color(0xFF141416),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E22)).statusBarsPadding().padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, contentDescription = "メニュー", tint = Color.White) }
                        LineNumberBadge(selectedLine.badgeCode, selectedLine.badgeColor, selectedLine.badgeTextColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(selectedLine.label.ifBlank { defaultTitle }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.width(8.dp))
                        HeaderOperationStatusChip(notices) { showNoticesDialogState.value = true }
                    }
                    IconButton(onClick = { if (!isLoadingState.value) refreshTrains(true) }) {
                        if (isLoadingState.value) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color(0xFFE85A1B), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Refresh, contentDescription = "更新", tint = Color(0xFFCCCCCC))
                    }
                }
            }
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF18181C))) {
                    MainViewTab.entries.forEach { tab ->
                        val active = activeTabState.value == tab
                        Column(modifier = Modifier.weight(1f).clickable { activeTabState.value = tab }.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tab.label, color = if (active) Color.White else Color(0xFF9E9EA8), fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(bottom = 8.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(if (active) Color(0xFF1E88E5) else Color.Transparent))
                        }
                    }
                }

                if (activeTabState.value == MainViewTab.STATION_TIMETABLE) {
                    StationTimetableView(
                        trains = trains,
                        timetablesMap = timetablesMapState.value,
                        timetableEntries = timetableEntriesState.value,
                        selectedLine = selectedLine,
                        dayKind = dayKind,
                        updatedLabel = updatedLabelState.value,
                        onSelectTrain = { selectedTrainState.value = it }
                    )
                }
                 else {
                    LazyRow(contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StatusFilter.entries) { sf ->
                            val active = selectedStatusState.value == sf
                            Box(modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (active) Color(0xFF37474F) else Color(0xFF28282E)).clickable { selectedStatusState.value = sf }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text(sf.label, color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1F1F25)).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF9E9EA8), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (queryState.value.isEmpty()) Text("列番検索（例: 467T, 640M）", color = Color(0xFF888892), fontSize = 14.sp)
                            BasicTextField(value = queryState.value, onValueChange = { queryState.value = it }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 14.sp), cursorBrush = SolidColor(Color(0xFFE85A1B)), modifier = Modifier.fillMaxWidth())
                        }
                        if (queryState.value.isNotEmpty()) Icon(Icons.Default.Close, contentDescription = "クリア", tint = Color(0xFFCCCCCC), modifier = Modifier.size(18.dp).clickable { queryState.value = "" })
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isOfflineState.value) "オフライン" else "該当: ${filteredTrains.size}件 (${dayKind.label})", color = Color(0xFF9E9EA8), fontSize = 12.sp)
                        Text("更新時刻:${updatedLabelState.value}", color = Color(0xFFCCCCCC), fontSize = 12.sp)
                    }
                    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        item(key = "header_inbound") { DirectionSectionHeader("上り", inboundTrains.size, Color(0xFF1E63B8), inboundExpandedState.value) { inboundExpandedState.value = !inboundExpandedState.value } }
                        if (inboundExpandedState.value) items(inboundTrains, key = { "up_${it.railway}_${it.trainNumber}" }) { item -> TrainStatusCard(item) { selectedTrainState.value = item } }
                        item(key = "header_outbound") { DirectionSectionHeader("下り", outboundTrains.size, Color(0xFF1F7A3E), outboundExpandedState.value) { outboundExpandedState.value = !outboundExpandedState.value } }
                        if (outboundExpandedState.value) items(outboundTrains, key = { "dn_${it.railway}_${it.trainNumber}" }) { item -> TrainStatusCard(item) { selectedTrainState.value = item } }
                    }
                }
            }
        }
    }

    val currentDetailTrain = selectedTrainState.value
    if (currentDetailTrain != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedTrainState.value = null },
            sheetState = sheetState,
            containerColor = Color(0xFF1E1E23),
            contentColor = Color.White
        ) {
            TrainDetailTimelineSheet(
                train = currentDetailTrain,
                dayKind = dayKind,
                updatedLabel = updatedLabelState.value,
                timetablesMap = timetablesMapState.value,
                timetableEntries = timetableEntriesState.value,
                onClose = { selectedTrainState.value = null }
            )
        }
    }

    if (showNoticesDialogState.value) LineOperationNoticesDialog(selectedLine.label, notices) { showNoticesDialogState.value = false }
}

private data class TimelinePositionState(val isBetweenStations: Boolean, val stationIndex: Int, val passedStopCount: Int)

private fun resolveTimelinePosition(train: TrainUiItem, stops: List<StationStopUi>): TimelinePositionState? {
    if (stops.isEmpty() || train.delayMinutes == null) return null
    val stopKeys = stops.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
    val locParts = splitLocationStations(train.currentLocation)
    val fromIdx = stopKeys.indexOf(canonicalStationKey(train.fromStation.ifBlank { locParts.firstOrNull().orEmpty() }))
    val toIdx = stopKeys.indexOf(canonicalStationKey(train.toStation.ifBlank { if (locParts.size >= 2) locParts.last() else "" }))
    if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
        val minIdx = minOf(fromIdx, toIdx)
        val maxIdx = maxOf(fromIdx, toIdx)
        return TimelinePositionState(true, (minIdx + 1).coerceAtMost(maxIdx).coerceAtMost(stops.lastIndex), minIdx + 1)
    }
    val atIdx = stops.indexOfFirst { it.isAtStation }
    if (atIdx >= 0) return TimelinePositionState(false, atIdx, atIdx)
    val single = if (fromIdx >= 0) fromIdx else toIdx
    return if (single >= 0) TimelinePositionState(false, single, single) else null
}

@Composable
private fun BlinkingTriangleMarker(modifier: Modifier = Modifier, color: Color = Color(0xFFFF5252)) {
    val density = LocalDensity.current
    val transition = rememberInfiniteTransition(label = "blink")
    val alpha by transition.animateFloat(1f, 0.15f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "alpha")
    Canvas(modifier = modifier.alpha(alpha)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val halfW = with(density) { 16.sp.toPx() } * 0.52f
        val halfH = with(density) { 16.sp.toPx() } * 0.46f
        val tri = Path().apply { moveTo(cx - halfW, cy - halfH); lineTo(cx + halfW, cy - halfH); lineTo(cx, cy + halfH); close() }
        drawPath(tri, color = color)
    }
}

private fun resolveFixedScheduleStops(
    train: TrainUiItem,
    dayKind: DayKind,
    timetablesMap: Map<String, List<StationStopUi>>,
    timetableEntries: Map<String, TimetableEntryData>
): List<StationStopUi> {
    val exactNo = normalizeExactTrainNumber(train.trainNumber)
    val isInb = isInboundDirection(train.railDirection)

    val matchingEntries = timetableEntries.values
        .distinctBy { it.entryKey.ifBlank { "${it.railway}::${it.trainNumber}::${it.railDirection}" } }
        .filter { entry ->
            val entryNo = normalizeExactTrainNumber(entry.trainNumber.ifEmpty { entry.entryKey })
            entry.stops.isNotEmpty() &&
                    entryNo == exactNo &&
                    (entry.dayKind == null || entry.dayKind == dayKind) &&
                    (entry.railDirection.isBlank() || isInboundDirection(entry.railDirection) == isInb)
        }
        .sortedBy { entry ->
            val firstKey = canonicalStationKey(entry.stops.first().stationKey.ifBlank { entry.stops.first().stationName })
            when {
                entry.railway.contains("Itsukaichi", true) || firstKey in ITSUKAICHI_LINE_STATION_KEYS -> 0
                entry.railway.contains("Ome", true) || firstKey in OME_LINE_STATION_KEYS -> 1
                else -> 2
            }
        }

    val candidateEntries = matchingEntries.ifEmpty {
        timetableEntries.values
            .distinctBy { it.entryKey.ifBlank { "${it.railway}::${it.trainNumber}" } }
            .filter { entry ->
                val entryNo = normalizeExactTrainNumber(entry.trainNumber.ifEmpty { entry.entryKey })
                entry.stops.isNotEmpty() &&
                        entryNo == exactNo &&
                        (entry.dayKind == null || entry.dayKind == dayKind)
            }
            .sortedBy { entry ->
                val firstKey = canonicalStationKey(entry.stops.first().stationKey.ifBlank { entry.stops.first().stationName })
                when {
                    entry.railway.contains("Itsukaichi", true) || firstKey in ITSUKAICHI_LINE_STATION_KEYS -> 0
                    entry.railway.contains("Ome", true) || firstKey in OME_LINE_STATION_KEYS -> 1
                    else -> 2
                }
            }
    }

    var fixedStops: List<StationStopUi> = emptyList()
    for (entry in candidateEntries) {
        val seg = deduplicateStopsOnSameRun(entry.stops, dayKind)
        fixedStops = if (fixedStops.isEmpty()) {
            seg
        } else {
            val junction = listOf("tachikawa", "nishitachikawa", "kokubunji", "haijima", "ome", "hachioji")
                .firstOrNull { j ->
                    fixedStops.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == j } &&
                            seg.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == j }
                }
            if (junction != null) stitchStopsAtJunction(fixedStops, seg, junction) else fixedStops + seg
        }
    }

    if (fixedStops.isEmpty()) {
        fixedStops = deduplicateStopsOnSameRun(
            matchStopsByTrainNumber(timetablesMap, train.railway, train.trainNumber),
            dayKind
        )
    }

    val liveStops = deduplicateStopsOnSameRun(train.stops, dayKind)
    if (fixedStops.isEmpty()) return liveStops

    val liveByKey = liveStops.associateBy { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
    val merged: List<StationStopUi> = fixedStops.map { ref ->
        val key = canonicalStationKey(ref.stationKey.ifBlank { ref.stationName })
        val live = liveByKey[key]
        if (live == null) {
            ref
        } else {
            ref.copy(
                scheduledArr = ref.scheduledArr ?: live.scheduledArr,
                scheduledDep = ref.scheduledDep ?: live.scheduledDep,
                estimatedArr = live.estimatedArr ?: ref.estimatedArr,
                estimatedDep = live.estimatedDep ?: ref.estimatedDep,
                isPassing = ref.isPassing && live.isPassing,
                hasMarkerBefore = live.hasMarkerBefore || ref.hasMarkerBefore,
                isAtStation = live.isAtStation || ref.isAtStation,
                throughLineLabel = ref.throughLineLabel ?: live.throughLineLabel
            )
        }
    }

    val fixedKeys = merged.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }.toSet()
    val extraLive = liveStops.filter { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) !in fixedKeys }
    return if (extraLive.isEmpty()) merged else mergeMatchingTrainStops(merged, extraLive, canonicalStationKey(train.destinationKey))
}

private fun prependEarlierSectionIfMatches(
    currentStops: List<StationStopUi>,
    candidateStops: List<StationStopUi>,
    dayKind: DayKind
): List<StationStopUi> {
    val cur = deduplicateStopsOnSameRun(currentStops, dayKind)
    val cand = deduplicateStopsOnSameRun(candidateStops, dayKind)
    if (cur.isEmpty()) return cand
    if (cand.isEmpty()) return cur

    val curKeys = cur.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
    val candKeys = cand.map { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) }
    val curKeySet = curKeys.toSet()

    // 候補側に「現在の先頭駅より前の駅」が含まれているか確認
    val junctions = listOf("tachikawa", "nishitachikawa", "haijima", "kokubunji", "ome", "hachioji", "mitaka", "shinjuku")
    val junction = junctions.firstOrNull { j ->
        val cIdx = candKeys.indexOf(j)
        val rIdx = curKeys.indexOf(j)
        cIdx > 0 && rIdx >= 0 && candKeys.take(cIdx).any { it.isNotEmpty() && it !in curKeySet }
    }

    if (junction != null) {
        val cIdx = candKeys.indexOf(junction)
        val rIdx = curKeys.indexOf(junction)
        val prefix = cand.subList(0, cIdx)
        val joinedStation = mergeStopAtJunction(cand[cIdx], cur[rIdx])
        val suffix = cur.subList(rIdx + 1, cur.size)
        return prefix + joinedStation + suffix
    }

    // 接続駅が重複していない隣接区間（例: 国分寺で切れている等）の保険
    val curFirst = curKeys.firstOrNull().orEmpty()
    val candLast = candKeys.lastOrNull().orEmpty()
    val isAdjacentPrefix =
        (candLast == "nishitachikawa" && curFirst == "tachikawa") ||
                (candLast == "tachikawa" && curFirst == "nishitachikawa") ||
                (candLast == "kunitachi" && (curFirst == "tachikawa" || curFirst == "nishikokubunji")) ||
                (candLast == "kokubunji" && curFirst == "nishikokubunji") ||
                (candLast == "kumagawa" && curFirst == "haijima")

    if (isAdjacentPrefix && candKeys.any { it.isNotEmpty() && it !in curKeySet }) {
        return cand.filter { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) !in curKeySet } + cur
    }

    return cur
}

private fun buildScheduleWithDelayFromTrainNumber(
    train: TrainUiItem,
    dayKind: DayKind,
    timetablesMap: Map<String, List<StationStopUi>>,
    timetableEntries: Map<String, TimetableEntryData>
): List<StationStopUi> {
    val exactNo = normalizeExactTrainNumber(train.trainNumber)
    if (exactNo.isEmpty()) return train.stops

    // 1. 列番＋曜日が一致する全路線の時刻表エントリをかき集め、青梅線・五日市線を先頭にする
    val orderedEntries = timetableEntries.values
        .filter { entry ->
            val entryNo = normalizeExactTrainNumber(entry.trainNumber.ifEmpty { entry.entryKey })
            entry.stops.isNotEmpty() &&
                    entryNo == exactNo &&
                    (entry.dayKind == null || entry.dayKind == dayKind)
        }
        .distinctBy { entry ->
            val firstKey = canonicalStationKey(entry.stops.first().stationKey.ifBlank { entry.stops.first().stationName })
            val lastKey = canonicalStationKey(entry.stops.last().stationKey.ifBlank { entry.stops.last().stationName })
            "${entry.railway}::${normalizeExactTrainNumber(entry.trainNumber)}::${entry.railDirection}::$firstKey->$lastKey"
        }
        .sortedBy { entry ->
            val firstKey = canonicalStationKey(entry.stops.first().stationKey.ifBlank { entry.stops.first().stationName })
            when {
                entry.railway.contains("Itsukaichi", true) || firstKey in ITSUKAICHI_LINE_STATION_KEYS -> 0
                entry.railway.contains("Ome", true) || firstKey in OME_LINE_STATION_KEYS -> 1
                else -> 2
            }
        }

    // 2. 結合して1本の通し時刻表にする（青梅〜立川〜東京）
    var scheduleStops: List<StationStopUi> = emptyList()
    for (entry in orderedEntries) {
        val seg = deduplicateStopsOnSameRun(entry.stops, dayKind)
        if (scheduleStops.isEmpty()) {
            scheduleStops = seg
            continue
        }
        val prepended = prependEarlierSectionIfMatches(scheduleStops, seg, dayKind)
        if (prepended.size > scheduleStops.size) {
            scheduleStops = prepended
            continue
        }
        val junction = listOf("tachikawa", "nishitachikawa", "kokubunji", "haijima", "ome", "hachioji")
            .firstOrNull { j ->
                scheduleStops.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == j } &&
                        seg.any { canonicalStationKey(it.stationKey.ifBlank { it.stationName }) == j }
            }
        scheduleStops = if (junction != null) {
            stitchStopsAtJunction(scheduleStops, seg, junction)
        } else {
            scheduleStops + seg
        }
    }

    // 3. entries で見つからなければ timetablesMap からフォールバック
    if (scheduleStops.isEmpty()) {
        scheduleStops = deduplicateStopsOnSameRun(
            matchStopsByTrainNumber(timetablesMap, train.railway, train.trainNumber),
            dayKind
        )
    }

    // 4. 時刻表自体が取れなかった場合だけ運行情報を使う
    if (scheduleStops.isEmpty()) return train.stops

    // 5. 運行情報の遅延（分）を全駅の定時時刻に加算して見込み時刻を作る
    val delayMin = if (train.status == "運休") 0 else (train.delayMinutes ?: 0).coerceAtLeast(0)
    val locKeys = splitLocationStations(train.currentLocation).map { canonicalStationKey(it) }.toSet()

    val result = scheduleStops.map { stop ->
        val key = canonicalStationKey(stop.stationKey.ifBlank { stop.stationName })
        val estArr = if (delayMin > 0) addMinutesToTimeLabel(stop.scheduledArr, delayMin) else stop.estimatedArr
        val estDep = if (delayMin > 0) addMinutesToTimeLabel(stop.scheduledDep, delayMin) else stop.estimatedDep
        stop.copy(
            estimatedArr = estArr,
            estimatedDep = estDep,
            isAtStation = key in locKeys
        )
    }
    val ensured = ensureDestinationStopPresent(result, train.destination, train.destinationKey)
    return sortStopsByScheduleOrder(ensured, isInboundDirection(train.railDirection))

}

private fun addMinutesToTimeLabel(timeLabel: String?, addMinutes: Int): String? {
    if (timeLabel.isNullOrBlank() || addMinutes <= 0) return timeLabel
    val m = Regex("""^(\d{1,2}):(\d{2})$""").find(timeLabel.trim()) ?: return timeLabel
    val h = m.groupValues[1].toIntOrNull() ?: return timeLabel
    val min = m.groupValues[2].toIntOrNull() ?: return timeLabel
    val total = (h * 60 + min + addMinutes) % (24 * 60)
    return "%02d:%02d".format(total / 60, total % 60)
}

@Composable
private fun TrainDetailTimelineSheet(
train: TrainUiItem,
dayKind: DayKind,
updatedLabel: String,
timetablesMap: Map<String, List<StationStopUi>> = emptyMap(),
timetableEntries: Map<String, TimetableEntryData> = emptyMap(),
onClose: () -> Unit
) {
    val resolvedLine = resolveLineFilter(train)
    val isExtra = isExtraTrainNumber(train.trainNumber) || train.status == OperationStatus.EXTRA_TRAIN.label
    val statusText = if (isExtra) OperationStatus.EXTRA_TRAIN.label else train.status
    val rawDelay = if (train.status == "運休") null else train.delayMinutes
    val delayMinutes = if (!isExtra && train.status != "運休" && (rawDelay ?: 0) > 0) rawDelay ?: 0 else 0
    val delayStyle = resolveDelayBadgeStyle(statusText, rawDelay, isExtra)
    val displayStops = remember(train, dayKind, timetablesMap, timetableEntries) {
        val base = buildScheduleWithDelayFromTrainNumber(train, dayKind, timetablesMap, timetableEntries)
        val hasBranch = base.any {
            val k = canonicalStationKey(it.stationKey.ifBlank { it.stationName })
            k in ITSUKAICHI_LINE_STATION_KEYS || k == "musashiitsukaichi"
        }
        val expanded = if (!hasBranch && base.any { it.hasAnyTime }) insertPassingStations(base) else base
        insertMissingStationsForTimeline(expanded)
    }
    val timelinePos = remember(train, displayStops) { resolveTimelinePosition(train, displayStops) }
    val throughLabel = remember(train, resolvedLine, displayStops) { resolveThroughConnectionLabel(train, resolvedLine, displayStops) }
    val destChangedCutoffIndex = remember(train, displayStops, timelinePos) {
        val isDestChanged = train.isDestinationChanged || train.status == "行先変更"
        if (!isDestChanged || displayStops.isEmpty()) return@remember -1
        val destKey = canonicalStationKey(train.destinationKey).ifEmpty { canonicalStationKey(train.destination) }
        val destNormName = cleanStationToken(train.destination).replace("ヶ", "ケ")
        if (destKey.isBlank() && destNormName.isBlank()) return@remember -1

        val startIdx = (timelinePos?.passedStopCount ?: 0).coerceIn(0, displayStops.lastIndex)
        val matchedIdx = (startIdx..displayStops.lastIndex).firstOrNull { idx ->
            val stop = displayStops[idx]
            val stopKey = canonicalStationKey(stop.stationKey.ifBlank { stop.stationName })
            val stopNormName = cleanStationToken(stop.stationName).replace("ヶ", "ケ")
            (destKey.isNotEmpty() && stopKey == destKey) ||
                    (destNormName.isNotEmpty() && stopNormName == destNormName)
        } ?: -1

        if (matchedIdx in 0 until displayStops.lastIndex) matchedIdx else -1
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(resolvedLine.badgeColor).padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text(formatDetailHeaderTitle(resolvedLine), color = if (resolvedLine == LineFilter.CHUO_SOBU) Color.Black else Color.White, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "閉じる", tint = Color(0xFFCCCCCC)) }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(train.trainNumber, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            TrainTypeBadge(train.trainType)
            Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(delayStyle.bgColor).padding(horizontal = 7.dp, vertical = 2.dp)) {
                Text(delayStyle.text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${train.destination.ifBlank { "行先不明" }}行", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            val originDisplay = displayStops.firstOrNull()?.stationName?.takeIf { it.isNotBlank() }
                ?: resolveOriginStationDisplayName(train, displayStops)
            Text("始発: $originDisplay", color = Color(0xFFCCCCCC), fontSize = 14.sp)
        }
        if (train.currentLocation.isNotBlank()) Text("現在地: ${train.currentLocation}", color = Color(0xFFBDBDBD), fontSize = 13.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Text("更新時刻:$updatedLabel", color = Color(0xFFCCCCCC), fontSize = 12.sp)
        }
        HorizontalDivider(color = Color(0xFF34343A), modifier = Modifier.padding(vertical = 8.dp))
        if (displayStops.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("この列車では時刻データの提供はありません。", color = Color(0xFFCCCCCC), fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(displayStops) { idx, stop ->
                    val showMarkerBefore = timelinePos != null && (stop.hasMarkerBefore || (timelinePos.isBetweenStations && timelinePos.stationIndex == idx))
                    val isCurrent = timelinePos != null && !timelinePos.isBetweenStations && timelinePos.stationIndex == idx
                    val isPassed = timelinePos != null && idx < timelinePos.passedStopCount
                    val isCancelledAfterDestChange =
                        destChangedCutoffIndex >= 0 && idx > destChangedCutoffIndex
                    if (showMarkerBefore && idx > 0) {
                        Row(modifier = Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(108.dp))
                            BlinkingTriangleMarker(modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("走行中", color = Color(0xFFFF5252), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth().height(if (stop.isPassing) 36.dp else 46.dp), verticalAlignment = Alignment.CenterVertically) {
                        val stationColor = when {
                            isCancelledAfterDestChange -> Color(0xFF9E9EA8)
                            isPassed -> Color(0xFF75757E)
                            stop.isPassing -> Color(0xFFC4C4CE)
                            isCurrent -> Color(0xFFFF8A80)
                            else -> Color.White
                        }
                        Text(stop.stationName, color = stationColor, fontWeight = if (stop.isPassing && !isPassed) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.width(108.dp))
                        Box(modifier = Modifier.width(32.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                if (idx > 0) drawLine(resolvedLine.lineColor, Offset(cx, 0f), Offset(cx, cy), 4f)
                                if (idx < displayStops.lastIndex || throughLabel != null) drawLine(resolvedLine.lineColor, Offset(cx, cy), Offset(cx, size.height), 4f)
                                if (!isCurrent) {
                                    drawCircle(if (stop.isAtStation) resolvedLine.lineColor else Color(0xFF232326), 6f, Offset(cx, cy))
                                    drawCircle(Color.White, 6f, Offset(cx, cy), style = Stroke(2.5f))
                                }
                            }
                            if (isCurrent) BlinkingTriangleMarker(modifier = Modifier.fillMaxSize())
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        val baseTime = stop.scheduledDep ?: stop.scheduledArr
                        val estTime = stop.estimatedDep ?: stop.estimatedArr
                        ?: if (!isPassed && delayMinutes > 0) addMinutesToTimeText(baseTime, delayMinutes) else null

                        if (isCancelledAfterDestChange) {
                            Text(
                                text = "運休",
                                color = if (isPassed) Color(0xFF75757E) else Color(0xFFC4C4CE),
                                fontSize = 15.sp,
                                fontWeight = if (!isPassed) FontWeight.Bold else FontWeight.Normal
                            )
                        } else if (stop.isPassing) {
                            Text(
                                text = "通過",
                                color = if (isPassed) Color(0xFF75757E) else Color(0xFFC4C4CE),
                                fontSize = 15.sp,
                                fontWeight = if (!isPassed) FontWeight.Bold else FontWeight.Normal
                            )
                        } else if (baseTime == null && estTime == null) {
                            Text(
                                text = "情報なし",
                                color = if (isPassed) Color(0xFF75757E) else Color(0xFF9E9EA8),
                                fontSize = 15.sp
                            )
                        } else if (!isPassed && estTime != null && baseTime != null && estTime != baseTime) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = baseTime,
                                    color = Color(0xFF8E8E98),
                                    fontSize = 15.sp,
                                    textDecoration = TextDecoration.LineThrough
                                )
                                Text(
                                    text = estTime,
                                    color = Color(0xFFE5485D),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            val shownTime = estTime ?: baseTime.orEmpty()
                            val timeColor = when {
                                isPassed -> Color(0xFF75757E)
                                delayMinutes > 0 -> Color(0xFFE5485D)
                                delayStyle.isOnTime -> Color(0xFF4ADE80)
                                else -> Color.White
                            }
                            Text(
                                text = shownTime,
                                color = timeColor,
                                fontSize = 16.sp,
                                fontWeight = if (delayStyle.isOnTime && !isPassed) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }

                }
                if (throughLabel != null) item { Text(throughLabel, color = Color(0xFFFFC107), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 150.dp, top = 8.dp, bottom = 16.dp)) }
            }
        }
    }
}

data class LineOperationNotice(val category: String, val detail: String)

@Composable
fun HeaderOperationStatusChip(notices: List<LineOperationNotice>, onClick: () -> Unit) {
    val label = notices.firstOrNull()?.category ?: "平常運転"
    val color = when {
        label.contains("運休") || label.contains("見合わせ") -> Color(0xFFEF233C)
        label.contains("遅延") -> Color(0xFFE85A1B)
        else -> Color(0xFF16A34A)
    }
    Surface(onClick = onClick, shape = RoundedCornerShape(6.dp), color = color) {
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@Composable
private fun OtherInfoScreen(onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onBack)

    val sections = listOf(
        "データ出典・ライセンス" to
                "本アプリは公共交通オープンデータセンター（ODPT）の公開データを利用しています。" +
                "データ提供元の規約および各データセットのライセンス条件に基づき提供されており、" +
                "データの正確性・完全性・継続性を保証するものではありません。",
        "免責事項" to
                "・本アプリは鉄道事業者公式のアプリではありません。\n" +
                "・列車在線位置、遅延情報、駅時刻表、直通運転の結合表示、通知は参考情報であり、" +
                "これらを利用したことにより生じた損害・不利益について開発者は責任を負いません。\n" +
                "・実際の運行状況や振替輸送の案内は、各鉄道事業者の公式情報にご確認ください。",

        "データ利用に関するご注意" to
        "本アプリ（サービス）が利用する公共交通データは、公共交通オープンデータセンターにおいて提供されるものです。\n"+
        "公共交通事業者により提供されたデータを基にしていますが、必ずしも正確・完全なものとは限りません。\n"+
        "本アプリの表示内容について、公共交通事業者（鉄道会社等）への直接のお問い合わせは行わないでください。\n"+
        "本アプリに関するお問い合わせは、以下の連絡先までお願いいたします。\n"+
        "[むさちゅう / musatyuu@gmail.com / https://chuolinee233.jimdofree.com/%E3%81%8A%E5%95%8F%E3%81%84%E5%90%88%E3%82%8F%E3%81%9B/]",
    )

    Scaffold(
        containerColor = Color(0xFF141416),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E22))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "← 戻る",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "その他",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            sections.forEach { section ->
                val heading = section.first
                val body = section.second
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF222228))
                        .border(1.dp, Color(0xFF383842), RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = heading,
                        color = Color(0xFFFFC107),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = body,
                        color = Color(0xFFE2E2EA),
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }

        }
    }
}

@Composable
fun LineOperationNoticesDialog(lineTitle: String, notices: List<LineOperationNotice>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF2B2B2E), modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(lineTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(notices) { n ->
                        Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF222225), RoundedCornerShape(10.dp)).padding(10.dp)) {
                            Text(n.category, color = Color(0xFFFFC107), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(n.detail, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
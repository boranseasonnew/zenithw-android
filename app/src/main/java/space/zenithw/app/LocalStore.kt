package space.zenithw.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class LocalStore(context: Context) {
    private val preferences=context.getSharedPreferences("zenithw_v2",Context.MODE_PRIVATE)
    private val mutableJobs=MutableStateFlow(loadJobs())
    val jobs=mutableJobs.asStateFlow()
    var themeMode: String
        get()=preferences.getString("themeMode","dark").orEmpty().takeIf { it in setOf("system","light","dark") } ?: "dark"
        set(value) { preferences.edit().putString("themeMode",value.takeIf { it in setOf("system","light","dark") } ?: "dark").apply() }
    private val resolver=context.contentResolver
    var animations: Boolean
        get()=preferences.getBoolean("animations",android.provider.Settings.Global.getFloat(
            resolver,android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f)
        set(value) { preferences.edit().putBoolean("animations",value).apply() }
    var dynamicColors: Boolean
        get()=preferences.getBoolean("dynamicColors",false)
        set(value) { preferences.edit().putBoolean("dynamicColors",value).apply() }
    var configureBeforeDownload: Boolean
        get()=preferences.getBoolean("configureBeforeDownload",true)
        set(value) { preferences.edit().putBoolean("configureBeforeDownload",value).apply() }
    var rememberDownloadChoices: Boolean
        get()=preferences.getBoolean("rememberDownloadChoices",true)
        set(value) { preferences.edit().putBoolean("rememberDownloadChoices",value).apply() }
    var showMediaPreview: Boolean
        get()=preferences.getBoolean("showMediaPreview",true)
        set(value) { preferences.edit().putBoolean("showMediaPreview",value).apply() }
    var keepHistory: Boolean
        get()=preferences.getBoolean("keepHistory",true)
        set(value) {
            synchronized(this) {
                preferences.edit().putBoolean("keepHistory",value).commit()
                persistJobs(mutableJobs.value,true)
            }
        }
    var updateIntervalHours: Int
        get()=preferences.getInt("updateIntervalHours",24).coerceIn(1,168)
        set(value) { preferences.edit().putInt("updateIntervalHours",value.coerceIn(1,168)).apply() }
    var outputDirectory: String
        get()=preferences.getString("outputDirectory","").orEmpty()
        set(value) { preferences.edit().putString("outputDirectory",value).apply() }
    var separateMediaFolders: Boolean
        get()=preferences.getBoolean("separateMediaFolders",false)
        set(value) { preferences.edit().putBoolean("separateMediaFolders",value).apply() }
    var language: String
        get()=AppLanguage.valid(preferences.getString("language","tr") ?: "tr")
        set(value) { preferences.edit().putString("language",AppLanguage.valid(value)).apply() }
    var autoUpdate: Boolean
        get()=!BuildConfig.F_DROID && preferences.getBoolean("autoUpdate",true)
        set(value) { preferences.edit().putBoolean("autoUpdate",value).apply() }
    var channel: String
        get()=preferences.getString("channel","stable") ?: "stable"
        set(value) { preferences.edit().putString("channel",value).apply() }
    var lastEngineVersion: String
        get()=preferences.getString("engineVersion","Birlikte gelen sürüm") ?: ""
        set(value) { preferences.edit().putString("engineVersion",value).apply() }
    var lastEngineCheck: Long
        get()=preferences.getLong("engineChecked",0)
        set(value) { preferences.edit().putLong("engineChecked",value).apply() }
    var selectedCookieId: String?
        get()=preferences.getString("selectedCookieId",null)
        set(value) { preferences.edit().putString("selectedCookieId",value).apply() }
    var defaultOptions: DownloadOptions
        get()=runCatching {
            preferences.getString("defaults",null)?.let { DownloadOptions.from(JSONObject(it)) }
                ?: DownloadOptions(embedThumbnail=true)
        }.getOrDefault(DownloadOptions(embedThumbnail=true))
        set(value) {
            preferences.edit().putString("defaults",value.copy(cookieId=null,scheduledAt=0,selectedFormat="",
                filenameOverride="",clipStart="",clipEnd="",clipRanges=emptyList(),exactCuts=false,mergeClips=false,customArguments="").json().toString()).apply()
        }
    var concurrentDownloads: Int
        get()=preferences.getInt("concurrentDownloads",2).coerceIn(1,5)
        set(value) { preferences.edit().putInt("concurrentDownloads",value.coerceIn(1,5)).apply() }
    var oneTapShare: Boolean
        get()=preferences.getBoolean("oneTapShare",false)
        set(value) { preferences.edit().putBoolean("oneTapShare",value).apply() }
    var smartEnabled: Boolean
        get()=preferences.getBoolean("smartEnabled",false)
        set(value) { preferences.edit().putBoolean("smartEnabled",value).apply() }
    fun sourceProfile(url: String): DownloadOptions?=runCatching {
        preferences.getString("profile:"+SourceIdentity.platform(url),null)?.let { DownloadOptions.from(JSONObject(it)) }
    }.getOrNull()
    @Synchronized fun saveSourceProfile(url: String,options: DownloadOptions): Boolean {
        val clean=portableOptions(options)
        val hosts=preferences.all.keys.filter { it.startsWith("profile:") }
        if(hosts.size>=100 && "profile:"+SourceIdentity.platform(url) !in hosts) return false
        preferences.edit().putString("profile:"+SourceIdentity.platform(url),clean.json().toString()).apply()
        return true
    }
    @Synchronized fun removeEntry(id: String) {
        val next=mutableJobs.value.filterNot { it.id==id }
        persistJobs(next,true);mutableJobs.value=next
    }
    @Synchronized fun reorder(ids: List<String>) {
        val order=ids.withIndex().associate { it.value to it.index.toLong() }
        val next=mutableJobs.value.map { job -> order[job.id]?.let { job.copy(queueOrder=it) } ?: job }
        persistJobs(next,true);mutableJobs.value=next
    }
    private val mutableLogs=MutableStateFlow<List<String>>(emptyList())
    val logs=mutableLogs.asStateFlow()
    private val mutableTaskLogs=MutableStateFlow<Map<String,List<String>>>(emptyMap())
    val taskLogs=mutableTaskLogs.asStateFlow()
    @Synchronized fun log(message: String,jobId: String?=null) {
        val safe=message.replace(Regex("(?i)(?:https?|socks4a?|socks5h?)://[^\\s]+"),"[link]")
            .replace(Regex("(?i)(authorization|cookie|set-cookie|password|token|api[_-]?key)(\\s*[:=]\\s*|\\s+)[^\\r\\n]+"),"$1=[hidden]")
            .replace(Regex("[\\r\\n\\u0000]")," ").take(500)
        val time=java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.ROOT).format(java.util.Date())
        val line="$time  $safe"
        mutableLogs.value=(mutableLogs.value+line).takeLast(250)
        if(!jobId.isNullOrBlank()) {
            val next=LinkedHashMap(mutableTaskLogs.value)
            val previous=next.remove(jobId).orEmpty()
            next[jobId]=(previous+line).takeLast(400)
            while(next.size>40) next.remove(next.keys.first())
            mutableTaskLogs.value=next
        }
    }
    @Synchronized fun clearLogs() { mutableLogs.value=emptyList();mutableTaskLogs.value=emptyMap() }
    private fun loadJobs(): List<DownloadJob> = runCatching {
        val array=JSONArray(preferences.getString("jobs","[]"))
        (0 until array.length()).mapNotNull { runCatching { DownloadJob.from(array.getJSONObject(it)) }.getOrNull() }
            .filter { preferences.getBoolean("keepHistory",true) || it.state in setOf(JobState.QUEUED,JobState.RUNNING,JobState.SAVING,JobState.PAUSED) }
    }.getOrDefault(emptyList())
    private var lastProgressSave=0L
    @Synchronized fun put(job: DownloadJob) {
        val list=(mutableJobs.value.filterNot { it.id==job.id } + job).sortedByDescending { it.createdAt }
        val before=mutableJobs.value.firstOrNull { it.id==job.id }
        val durable=before==null || before.state!=job.state || before.files!=job.files || before.notes!=job.notes || before.title!=job.title ||
            before.thumbnail!=job.thumbnail || before.durationSeconds!=job.durationSeconds || before.options!=job.options ||
            before.priority!=job.priority || before.queueOrder!=job.queueOrder || before.favorite!=job.favorite || before.collection!=job.collection || before.retryCount!=job.retryCount
        val now=android.os.SystemClock.elapsedRealtime()
        // Publish UI samples frequently; persist progress at most once a second.
        // Queue changes, completed files and terminal states remain durable.
        if(durable || now-lastProgressSave>=1000) {
            persistJobs(list,durable)
            lastProgressSave=now
        }
        mutableJobs.value=list
    }
    @Synchronized internal fun recordPublishedFiles(id: String, files: List<String>): Boolean {
        val jobs=mutableJobs.value
        val index=jobs.indexOfFirst { it.id==id && it.state==JobState.SAVING }
        if(index<0) return false
        val next=jobs.toMutableList()
        next[index]=jobs[index].copy(files=files.toList())
        if(!persistJobs(next,true)) return false
        mutableJobs.value=next
        return true
    }
    private fun persistJobs(jobs: List<DownloadJob>,synchronous: Boolean): Boolean {
        val durableJobs=if(keepHistory)jobs else jobs.filter { it.state in setOf(JobState.QUEUED,JobState.RUNNING,JobState.SAVING,JobState.PAUSED) }
        val edit=preferences.edit().putString("jobs",JSONArray(durableJobs.map { it.json() }).toString())
        if(synchronous) return edit.commit()
        edit.apply()
        return true
    }
    @Synchronized fun change(id: String, edit: (DownloadJob)->DownloadJob) {
        mutableJobs.value.find { it.id==id }?.let { put(edit(it)) }
    }
    fun get(id: String)=mutableJobs.value.find { it.id==id }
}

internal class CookieSessionException(cause: Throwable? = null) : IllegalStateException("SESSION_UNAVAILABLE", cause)

class CookieVault(private val context: Context) {
    private val preferences=context.getSharedPreferences("zenithw_cookie_vault",Context.MODE_PRIVATE)
    private val alias="zenithw_v2_cookie_key"
    private fun key(): SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }
    fun profiles(): List<CookieProfile> = preferences.all.values.mapNotNull { raw ->
        runCatching {
            val data=JSONObject(raw as String)
            CookieProfile(data.getString("id"),data.getString("host"),data.getInt("count"),data.getLong("updated"))
        }.getOrNull()
    }.sortedByDescending { it.updatedAt }
    @Synchronized fun capture(host: String, header: String,userAgent: String=""): CookieProfile {
        require(host.isNotBlank() && !host.any { it.isISOControl() })
        val cookies=header.split(';').mapNotNull { value ->
            val pair=value.trim().split('=',limit=2)
            if(pair.size==2 && pair[0].isNotBlank() && pair.none { it.contains('\t') || it.contains('\n') || it.contains('\r') })
                pair[0] to pair[1] else null
        }
        require(cookies.isNotEmpty()) { "Bu siteden henüz oturum bilgisi alınamadı." }
        val domain=host.lowercase()
        val existing=profiles().firstOrNull { it.host==domain }
        val id=existing?.id ?: UUID.randomUUID().toString()
        val cookieText="# Netscape HTTP Cookie File\n"+cookies.joinToString("\n") {
            "$domain\tFALSE\t/\tTRUE\t0\t${it.first}\t${it.second}"
        }+"\n"
        return save(id,domain,cookies.size,cookieText,userAgent)
    }
    @Synchronized fun importNetscape(text: String): CookieProfile {
        require(text.startsWith("# Netscape HTTP Cookie File") || text.startsWith("# HTTP Cookie File"))
        require(!text.contains('\u0000'))
        val lines=text.lineSequence().filter { it.isNotBlank() && (!it.startsWith("#") || it.startsWith("#HttpOnly_")) }.toList()
        require(lines.isNotEmpty() && lines.size<=2000)
        val rows=lines.map { line ->
            val fields=line.removePrefix("#HttpOnly_").split('\t')
            require(fields.size==7)
            require(fields[0].matches(Regex("\\.?[a-zA-Z0-9.-]+")))
            require(fields[1] in listOf("TRUE","FALSE") && fields[3] in listOf("TRUE","FALSE"))
            require(fields[2].startsWith("/") && fields[4].toLongOrNull()?.let { it>=0 }==true)
            require(fields[5].isNotBlank() && fields.none { value -> value.any { it.isISOControl() } })
            fields
        }
        val hosts=rows.map { it[0].removePrefix(".") }.distinct()
        val host=if(hosts.size==1) hosts.first() else "${hosts.first()} +${hosts.size-1} site"
        return save(UUID.randomUUID().toString(),host,rows.size,"# Netscape HTTP Cookie File\n"+lines.joinToString("\n")+"\n", domains = hosts)
    }
    private fun save(id: String,host: String,count: Int,text: String,userAgent: String="", domains: List<String> = listOf(host)): CookieProfile {
        require(userAgent.length<=1024 && userAgent.none(Char::isISOControl))
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key()) }
        val encrypted=cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        val updated=maxOf(System.currentTimeMillis(), revision(id) + 1)
        val data=JSONObject().put("id",id).put("host",host).put("count",count)
            .put("updated",updated).put("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP))
            .put("payload",Base64.encodeToString(encrypted,Base64.NO_WRAP)).put("userAgent",userAgent)
            .put("domains", JSONArray(domains))
        require(preferences.edit().putString(id,data.toString()).commit())
        return CookieProfile(id,host,count,updated)
    }
    internal data class SessionIdentity(val revision: Long, val userAgent: String)

    internal fun exists(id: String?) = id == null || preferences.contains(id)

    private fun record(id: String): JSONObject = try {
        val raw = preferences.getString(id, null) ?: throw CookieSessionException()
        JSONObject(raw).also {
            if (it.optString("id") != id || it.optString("iv").isBlank() || it.optString("payload").isBlank()) {
                throw CookieSessionException()
            }
        }
    } catch (error: CookieSessionException) {
        throw error
    } catch (error: Exception) {
        throw CookieSessionException(error)
    }

    internal fun identity(id: String?): SessionIdentity? = id?.let {
        val data = record(it)
        val agent = data.optString("userAgent").takeIf { value ->
            value.length <= 1024 && value.none(Char::isISOControl)
        }.orEmpty()
        SessionIdentity(data.optLong("updated"), agent)
    }

    internal fun idForUrl(id: String?, url: String): String? {
        if (id == null || !exists(id)) return id
        val data = record(id)
        val saved = data.optJSONArray("domains")
        val domains = when {
            saved != null -> List(saved.length()) { saved.getString(it) }
            !data.optString("host").contains(' ') -> listOf(data.optString("host"))
            else -> {
                // Older imported profiles stored only a display label alongside the encrypted file.
                val bytes = decrypt(data)
                try {
                    bytes.toString(Charsets.UTF_8).lineSequence()
                        .filter { it.isNotBlank() && (!it.startsWith("#") || it.startsWith("#HttpOnly_")) }
                        .map { it.removePrefix("#HttpOnly_").substringBefore('\t') }.distinct().toList()
                } finally {
                    bytes.fill(0)
                }
            }
        }
        return id.takeIf { CookieScope.matches(url, domains) }
    }

    @Synchronized internal fun requireAvailable(id: String?) {
        if (id != null) decrypt(record(id)).fill(0)
    }

    private fun decrypt(data: JSONObject): ByteArray = try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(data.getString("iv"), Base64.NO_WRAP)))
        }
        cipher.doFinal(Base64.decode(data.getString("payload"), Base64.NO_WRAP))
    } catch (error: Exception) {
        throw CookieSessionException(error)
    }

    @Synchronized fun temporaryFile(id: String?, directory: File): File? {
        if(id==null) return null
        val destination = File(directory, "session.txt")
        try {
            val bytes = decrypt(record(id))
            try {
                destination.writeBytes(bytes)
            } finally {
                bytes.fill(0)
            }
            return destination
        } catch (error: Exception) {
            destination.delete()
            throw error
        }
    }
    fun userAgent(id: String?): String = id?.let { preferences.getString(it,null) }?.let {
        runCatching { JSONObject(it).optString("userAgent").takeIf { ua -> ua.length<=1024 && ua.none(Char::isISOControl) } }.getOrNull()
    }.orEmpty()
    fun revision(id: String?): Long = id?.let { preferences.getString(it,null) }?.let {
        runCatching { JSONObject(it).optLong("updated") }.getOrNull()
    } ?: 0L
    @Synchronized fun remove(id: String): Boolean = preferences.edit().remove(id).commit()
}

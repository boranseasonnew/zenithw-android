package space.zenithw.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReleaseSmokeTest {
    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ZenithApplication
    private fun options()=DownloadOptions(mode=MediaMode.AUDIO,height=720,container="mkv",audioFormat="mp3",
        audioBitrate=192,subtitles=true,autoSubtitles=true,subtitleLanguages="tr.*",playlist=true,
        wifiOnly=true,embedMetadata=false,embedThumbnail=true,downloadThumbnail=true,thumbnailFormat="png",
        sponsorBlock=true,useAria2=true,ariaConnections=8,fragments=8,retries=5,speedLimitKbps=512,
        networkMode="ipv4",playlistOrder="reverse",playlistErrors="stop",sponsorAction="mark",writeDescription=true,downloadArchive=true,keepOriginal=true,sleepSeconds=3,timeout=60,proxy="socks5://127.0.0.1:1080",filenameTemplate="%(title)s.%(ext)s")

    @Test fun saveSettings() {
        app.store.animations=false
        app.store.language="de"
        app.store.autoUpdate=false
        app.store.channel="nightly"
        app.store.defaultOptions=options().copy(scheduledAt=1234,selectedFormat="temporary",cookieId="temporary")
        val profile=app.vault.capture("example.org","session=test")
        app.store.selectedCookieId=profile.id
        // Flush outstanding apply writes before the shell force-stops this process.
        assertTrue(app.getSharedPreferences("zenithw_v2",0).edit().putString("smokeCookie",profile.id).commit())
    }

    @Test fun restoreSettings() {
        val restored=LocalStore(app)
        assertEquals("de",restored.language)
        assertFalse(restored.autoUpdate)
        // The emulator also disables system animations, so check the stored override explicitly.
        assertTrue(app.getSharedPreferences("zenithw_v2",0).contains("animations"))
        assertFalse(restored.animations)
        assertEquals("nightly",restored.channel)
        assertEquals(options(),restored.defaultOptions)
        val id=app.getSharedPreferences("zenithw_v2",0).getString("smokeCookie",null)
        assertNotNull(id)
        assertEquals(id,restored.selectedCookieId)
        assertTrue(app.vault.profiles().any { it.id==id })
        val model=ZenithViewModel(app)
        assertFalse(model.screen.value.animations)
        assertEquals(id,model.screen.value.cookieId)
        assertEquals("nightly",model.screen.value.channel)
        assertFalse(model.screen.value.autoUpdate)
        assertEquals("de",model.screen.value.language)
        assertEquals(options(),model.screen.value.defaults)
    }

    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private fun nodes(
        root: android.view.accessibility.AccessibilityNodeInfo? = instrumentation.uiAutomation.rootInActiveWindow,
    ): List<android.view.accessibility.AccessibilityNodeInfo> {
        val result=mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
        fun visit(node: android.view.accessibility.AccessibilityNodeInfo) {
            result.add(node)
            for(index in 0 until node.childCount) node.getChild(index)?.let(::visit)
        }
        root?.let(::visit)
        return result
    }
    private fun waitForLabel(label: String): android.view.accessibility.AccessibilityNodeInfo {
        val deadline=android.os.SystemClock.uptimeMillis()+8000
        while(android.os.SystemClock.uptimeMillis()<deadline) {
            // Compose exposes virtual accessibility nodes. Walk them directly instead of
            // using the platform text-search method, which need not search virtual children.
            nodes().firstOrNull { matchesLabel(it,label) }?.let { return it }
            android.os.SystemClock.sleep(100)
        }
        captureUi("missing-label")
        error("UI label missing: $label; visible: ${nodes().mapNotNull { it.text?.toString() }}")
    }
    private fun matchesLabel(node: android.view.accessibility.AccessibilityNodeInfo,label: String): Boolean {
        if(node.text?.toString()==label || node.contentDescription?.toString()==label) return true
        if(node.className?.toString()!="android.widget.EditText") return false
        if(android.os.Build.VERSION.SDK_INT>=26 && node.hintText?.toString()==label) return true
        // Some Compose/platform versions expose an empty editable value merged
        // with its label as ", Label". Match that exact form only, not substrings.
        return node.text?.toString()==", $label"
    }
    @Test fun accessibilityLabelMatcherHandlesEmptyMergedFieldsExactly() {
        val node=android.view.accessibility.AccessibilityNodeInfo.obtain()
        try {
            node.className="android.widget.EditText";node.text=", Bağlantı 1"
            assertTrue(matchesLabel(node,"Bağlantı 1"))
            assertFalse(matchesLabel(node,"Bağlantı 10"))
            assertFalse(matchesLabel(node,"Bağlantı"))
            node.className="android.widget.TextView"
            assertFalse(matchesLabel(node,"Bağlantı 1"))
            node.text="Bağlantı 1"
            assertTrue(matchesLabel(node,"Bağlantı 1"))
        } finally { node.recycle() }
    }
    private fun clickLabel(label: String) {
        val deadline=android.os.SystemClock.uptimeMillis()+8000
        while(android.os.SystemClock.uptimeMillis()<deadline) {
            var node=nodes().firstOrNull { (it.text?.toString()==label || it.contentDescription?.toString()==label) && it.isVisibleToUser }
            while(node!=null) {
                if(node.isClickable && node.isEnabled && node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) {
                    println("Clicked: $label")
                    instrumentation.waitForIdleSync()
                    return
                }
                node=node.parent
            }
            android.os.SystemClock.sleep(100)
        }
        captureUi("not-clickable")
        error("UI label not clickable: $label; visible: ${nodes().mapNotNull { it.text?.toString() }}")
    }
    private fun settledBounds(label: String): android.graphics.Rect {
        var previous=android.graphics.Rect().also { waitForLabel(label).getBoundsInScreen(it) }
        var stable=0
        repeat(40) {
            android.os.SystemClock.sleep(80)
            val current=android.graphics.Rect().also { waitForLabel(label).getBoundsInScreen(it) }
            stable=if(current==previous) stable+1 else 0
            if(stable>=3) return current
            previous=current
        }
        error("Layout did not settle for $label")
    }
    @Test fun languages() {
        assertEquals("Einstellungen",AppLanguage.context(app).getString(R.string.settings))
        app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        clickLabel("Einstellungen")
        clickLabel("Sprache")
        val labels=listOf("tr" to "Dil","en" to "Language","de" to "Sprache","fr" to "Langue","ru" to "Язык")
        var current="Deutsch"
        for((tag,label) in labels) {
            clickLabel(current)
            clickLabel(AppLanguage.choices.first { it.first==tag }.second)
            current=AppLanguage.choices.first { it.first==tag }.second
            waitForLabel(label)
            assertEquals(tag,app.store.language)
            val localized=AppLanguage.context(app,tag)
            assertEquals(localized.getString(R.string.download_error),
                AppLanguage.message(localized,"İndirme tamamlanamadı. Bağlantıyı veya seçili oturumu kontrol et."))
            val paste=mapOf("tr" to "Yapıştır","en" to "Paste","de" to "Einfügen","fr" to "Coller","ru" to "Вставить")
            assertEquals(paste[tag],localized.getString(R.string.paste))
            val eta=AppLanguage.message(localized,"Yaklaşık 2 dk 5 sn")
            assertTrue(eta.contains("2") && eta.contains("5"))
        }
        clickLabel(current);clickLabel("Türkçe")
        waitForLabel("Dil")
        instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        app.getSharedPreferences("zenithw_v2",0).edit().putBoolean("languagesChecked",true).commit()
    }

    private fun scrollToLabel(label: String) {
        repeat(35) {
            if(nodes().any { matchesLabel(it,label) && it.isVisibleToUser })return
            // A page-sized accessibility scroll can jump over a partially clipped row.
            // Move one category at a time with the same small swipe a person uses.
            val metrics=app.resources.displayMetrics
            val start=android.os.SystemClock.uptimeMillis()
            for(index in 0..10) {
                val action=when(index) { 0 -> android.view.MotionEvent.ACTION_DOWN; 10 -> android.view.MotionEvent.ACTION_UP; else -> android.view.MotionEvent.ACTION_MOVE }
                val event=android.view.MotionEvent.obtain(start,android.os.SystemClock.uptimeMillis(),action,
                    metrics.widthPixels*.5f,metrics.heightPixels*(.75f-.15f*index/10),0)
                event.source=android.view.InputDevice.SOURCE_TOUCHSCREEN
                instrumentation.uiAutomation.injectInputEvent(event,true)
                event.recycle();android.os.SystemClock.sleep(20)
            }
            android.os.SystemClock.sleep(200)
        }
        waitForLabel(label)
    }
    private fun captureUi(name: String) {
        val directory=java.io.File(app.getExternalFilesDir(null),"smoke-ui").apply { mkdirs() }
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            java.io.FileOutputStream(java.io.File(directory,"$name.png")).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
            bitmap.recycle()
        }
        java.io.File(directory,"$name.txt").writeText(nodes().mapNotNull { it.text?.toString() }.joinToString("\n"))
    }
    private fun openSettingsRoot() {
        app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
        android.os.SystemClock.sleep(400)
        clickLabel("Ayarlar")
        waitForLabel("Uygulama dili")
        android.os.SystemClock.sleep(250)
        captureUi("settings-root")
    }
    @Test fun settingsCategories() {
        app.store.language="tr"
        val entries=listOf("Dil" to "Türkçe","İndirme motoru" to "Şimdi güncelle","Video ve ses" to "Video kalitesi",
            "Dosya içeriği" to "Medya bilgilerini göm","Altyazılar" to "Altyazıları indir","SponsorBlock" to "Kategoriler",
            "Aria2c" to "Bağlantı sayısı","Bağlantı ve hız" to "Hız sınırı","Oynatma listeleri" to "Liste indirmeye izin ver",
            "Dosyalar ve arşiv" to "Dosya adı","Hazır profiller" to "Günlük","İşlem günlüğü" to "Temizle")
        for((entry,control) in entries) {
            openSettingsRoot()
            scrollToLabel(entry);clickLabel(entry)
            // The profile editor can fill the first viewport on compact screens.
            if(entry=="Hazır profiller") {
                waitForLabel("Dosya adı şablonu")
                scrollToLabel(control)
            }
            waitForLabel(control)
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            android.os.SystemClock.sleep(250)
            waitForLabel("Ayarlar")
        }
        openSettingsRoot()
        scrollToLabel("Tarayıcı oturumları");clickLabel("Tarayıcı oturumları");clickLabel("Yeni oturum bağla")
        waitForLabel("Site adresi")
        captureUi("cookie-address")
        assertFalse(nodes().any { it.text?.toString() in listOf("YouTube","Instagram","TikTok") })
        assertEquals("https://example.org",normalizeUrl("example.org"))
        assertEquals("https://example.org/login",normalizeUrl("https://example.org/login"))
        instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    }

    @Test fun hotfixHomeSettingsAndAbout() {
        val previousLanguage=app.store.language
        try {
            app.store.language="tr"
            app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
            val paste=settledBounds("Yapıştır")
            val download=settledBounds("İndir")
            val field=settledBounds("Video bağlantısı")
            assertTrue("Paste and download share the link field row", paste.centerX()>field.centerX() && download.left>=paste.right && paste.centerY() in field.top..field.bottom)
            assertTrue("The download icon has a spoken label", waitForLabel("İndir").contentDescription?.toString()=="İndir")
            captureUi("hotfix-home")
            openSettingsRoot()
            assertTrue("The engine must be the first settings category", settledBounds("İndirme motoru").top<settledBounds("Hakkında ve sürüm").top)
            captureUi("hotfix-settings")
            clickLabel("İndirme motoru");waitForLabel("Şimdi güncelle")
            captureUi("hotfix-engine")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            clickLabel("Hakkında ve sürüm");scrollToLabel("ZenithW ne için var?")
            assertTrue(waitForLabel("ZenithW ne için var?").isVisibleToUser)
            captureUi("hotfix-about")
            assertEquals(5,listOf("tr","en","de","fr","ru").map { AppLanguage.context(app,it).getString(R.string.about_mission_purpose) }.toSet().size)
        } finally { app.store.language=previousLanguage }
    }

    @Test fun updateChannels()=runBlocking {
        for(channel in listOf("stable","nightly","stable")) {
            app.store.channel=channel
            app.engine.initializeAndUpdate(force=true)
            val status=app.engine.status.value
            assertTrue("$channel engine was not ready",status.ready)
            assertNull("$channel update failed: ${status.warning}",status.warning)
            assertTrue(status.version.startsWith("$channel · "))
            assertEquals(status.version.substringAfter(" · "),app.engine.runtimeVersion())
            println("ENGINE VERIFIED: ${status.version}; actual runtime=${app.engine.runtimeVersion()}")
            assertEquals(status.version,app.store.lastEngineVersion)
            assertTrue(app.store.lastEngineCheck>0)
        }
    }
    @Test fun saveNightlyEngineForRestart()=runBlocking {
        app.store.autoUpdate=false
        app.store.channel="nightly"
        app.engine.initializeAndUpdate(force=true)
        assertNull(app.engine.status.value.warning)
        val actual=app.engine.runtimeVersion()
        assertEquals("nightly · $actual",app.store.lastEngineVersion)
        assertTrue(app.getSharedPreferences("zenithw_v2",0).edit().putString("smokeNightlyVersion",actual).commit())
        println("NIGHTLY SAVED: $actual")
    }
    @Test fun restoreNightlyEngineAfterRestart()=runBlocking {
        val saved=app.getSharedPreferences("zenithw_v2",0).getString("smokeNightlyVersion",null)
        assertNotNull(saved)
        assertEquals("nightly",app.store.channel)
        assertFalse(app.store.autoUpdate)
        app.engine.initializeAndUpdate(force=false)
        assertNull(app.engine.status.value.warning)
        assertEquals(saved,app.engine.runtimeVersion())
        assertEquals("nightly · $saved",app.store.lastEngineVersion)
        println("NIGHTLY RESTORED WITHOUT NETWORK UPDATE: $saved")
    }
    @Test fun historyDeleteCanBeCancelled() {
        val language=app.store.language
        val sample=DownloadJob(url="https://example.org/fixture",title="Yerel test videosu",
            state=JobState.COMPLETED,files=listOf("content://space.zenithw.fixture/sample.mp4"),
            durationSeconds=185,totalBytes=4620000)
        try {
            app.store.language="tr"
            app.store.put(sample)
            app.startActivity(android.content.Intent(app,MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
            clickLabel("İndirmeler")
            waitForLabel("Sil")
            captureUi("library-actions")
            clickLabel("Sil")
            waitForLabel(AppLanguage.context(app).getString(R.string.feature_delete_warning))
            clickLabel(AppLanguage.context(app).getString(R.string.cancel_download))
            assertNotNull(app.store.get(sample.id))
        } finally {
            app.store.removeEntry(sample.id)
            app.store.language=language
        }
    }

    @Test fun captureHomeDownloadCard() {
        val language=app.store.language
        val directory=java.io.File(app.cacheDir,"home-card-fixture").apply { mkdirs() }
        val job=DownloadJob(url="https://example.org/video",title="Örnek video",state=JobState.RUNNING,
            progress=36f,progressKnown=true,phase="downloading",detail="İndiriliyor",durationSeconds=185,
            bytesDownloaded=123_000_000,totalBytes=340_000_000,etaSeconds=92)
        val bitmap=android.graphics.Bitmap.createBitmap(960,540,android.graphics.Bitmap.Config.ARGB_8888)
        try {
            val canvas=android.graphics.Canvas(bitmap)
            val paint=android.graphics.Paint().apply { shader=android.graphics.LinearGradient(0f,0f,960f,540f,
                android.graphics.Color.rgb(44,82,106),android.graphics.Color.rgb(109,93,137),android.graphics.Shader.TileMode.CLAMP) }
            canvas.drawRect(0f,0f,960f,540f,paint)
            paint.shader=null;paint.color=android.graphics.Color.rgb(196,207,213)
            canvas.drawCircle(730f,125f,48f,paint)
            paint.color=android.graphics.Color.rgb(25,47,61)
            val path=android.graphics.Path().apply { moveTo(0f,540f);lineTo(0f,410f);lineTo(310f,175f);lineTo(610f,440f);lineTo(820f,270f);lineTo(960f,400f);lineTo(960f,540f);close() }
            canvas.drawPath(path,paint)
            val input=java.io.File(directory,"cover.png")
            input.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
            assertNotNull(JobArtwork(app).retain(job.id,listOf(input)))
            app.store.language="tr";app.store.put(job)
            app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
            waitForLabel("Örnek video");waitForLabel("3:05")
            waitForLabel("36%")
            android.os.SystemClock.sleep(700)
            captureUi("home-download-card")
        } finally {
            app.store.change(job.id) { it.copy(state=JobState.CANCELLED) }
            JobArtwork(app).cached(job.id)?.delete()
            bitmap.recycle();directory.listFiles()?.forEach { it.delete() };directory.delete()
            app.store.language=language
        }
    }

    @Test fun settingsKeepsScrollWhenReturningFromCategory() {
        val language=app.store.language
        try {
            app.store.language="tr"
            app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
            clickLabel("Ayarlar")
            scrollToLabel("Aralık, sıra ve hata davranışı")
            val before=settledBounds("Aralık, sıra ve hata davranışı")
            clickLabel("Oynatma listeleri")
            waitForLabel("Liste indirmeye izin ver")
            clickLabel("Ayarlara dön")
            val after=settledBounds("Aralık, sıra ve hata davranışı")
            assertTrue("Settings scroll moved: $before -> $after",kotlin.math.abs(before.top-after.top)<32)
            captureUi("settings-scroll-restored")
        } finally { app.store.language=language }
    }

    @Test fun singleMediaPlaylistSelection() {
        val source="https://www.instagram.com/reel/fixture/"
        val single=org.json.JSONObject("""{"id":"fixture","title":"Reel","url":"https://cdn.example.org/expiring.mp4"}""")
        assertEquals(listOf(PlaylistEntry(1,"Reel",source)),playlistEntries(single,source))
        assertTrue(playlistEntries(org.json.JSONObject("""{"_type":"playlist","entries":[]}"""),source).isEmpty())
        val list=org.json.JSONObject("""{"entries":[null,{"id":"dQw4w9WgXcQ","title":"First","playlist_index":1},{"url":"https://example.org/second","title":"Second","playlist_index":1}]}""")
        val entries=playlistEntries(list,source)
        assertEquals(2,entries.size)
        assertEquals(2,entries.map { it.index }.toSet().size)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ",entries.first().url)
    }

    @Test fun bulkLinkDraft() {
        instrumentation.runOnMainSync {
            val model=ZenithViewModel(app)
            val first=model.screen.value.bulkLinks.single().id
            model.bulkLink(first,"https://example.org/one")
            model.addBulkLink()
            val second=model.screen.value.bulkLinks.last().id
            model.bulkLink(second,"https://example.org/two\nhttps://example.org/three")
            model.bulkMode(MediaMode.AUDIO)
            model.tab(2);model.tab(4)
            assertEquals(listOf("https://example.org/one","https://example.org/two","https://example.org/three"),model.screen.value.bulkLinks.map { it.url })
            assertEquals(MediaMode.AUDIO,model.screen.value.bulkMode)
            model.removeBulkLink(first)
            assertEquals(second,model.screen.value.bulkLinks.first().id)
            repeat(60) { model.addBulkLink() }
            assertEquals(50,model.screen.value.bulkLinks.size)
            model.bulkLink(second,"https://example.org/a\nhttps://example.org/b")
            assertEquals("https://example.org/two",model.screen.value.bulkLinks.first().url)
            model.screen.value.bulkLinks.map { it.id }.forEach(model::removeBulkLink)
            assertEquals("",model.screen.value.bulkLinks.single().url)
        }
    }

    private fun openBulk() {
        if (app.resources.configuration.screenWidthDp<840) clickLabel("Diğer")
        clickLabel("Toplu indirme ve komutlar")
    }

    @Test fun bulkWorkspace() {
        app.store.language="tr"
        app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
        openBulk()
        waitForLabel("Bağlantı 1")
        clickLabel("Satır ekle")
        waitForLabel("Bağlantı 2")
        clickLabel("Ayarlar")
        waitForLabel("Uygulama dili")
        openBulk()
        waitForLabel("Bağlantı 2")
        clickLabel("Bağlantı 2 satırını sil")
        waitForLabel("Bağlantı 1")
        captureUi("bulk-workspace")
    }

    @Test fun remuxConvertAndProfilesOpenSeparately() {
        val previousLanguage = app.store.language
        try {
            app.store.language = "tr"
            app.startActivity(android.content.Intent(app, MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
            openSettingsRoot()
            scrollToLabel("Araçlar")
            clickLabel("Araçlar")
            assertTrue(settledBounds("Remux").top < settledBounds("Convert").top)
            assertFalse(nodes().any { it.text?.toString() == "Profiller ve dosya adları" && it.isVisibleToUser })
            clickLabel("Remux")
            waitForLabel("Yerel dosya seç")
            captureUi("remux-sheet")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            clickLabel("Convert")
            waitForLabel("Yerel dosya seç")
            captureUi("convert-sheet")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            openSettingsRoot()
            scrollToLabel("Hazır profiller")
            clickLabel("Hazır profiller")
            waitForLabel("Akıllı mod önerileri")
            assertEquals(800 to 600, ImageResize.dimensions(1600, 1200, "800", "", true))
            assertEquals(640 to 240, ImageResize.dimensions(1600, 1200, "640", "240", false))
            assertTrue(runCatching { ImageResize.dimensions(1600, 1200, "8192", "8192", false) }.isFailure)
            assertEquals(12, AppLanguage.choices.size)
            assertEquals(12, AppLanguage.choices.map { AppLanguage.context(app, it.first).getString(R.string.image_tool_title) }.distinct().size)
        } finally {
            app.store.language = previousLanguage
        }
    }

    @Test fun sealWorkspaceControls() {
        val previousPreview=app.store.showMediaPreview
        val previousConfigure=app.store.configureBeforeDownload
        val previousTheme=app.store.themeMode
        val previousOptions=app.store.defaultOptions
        val previousLanguage=app.store.language
        try {
            app.store.language="tr"
            app.store.showMediaPreview=false;app.store.configureBeforeDownload=true;app.store.themeMode="dark"
            // Save/restore coverage intentionally leaves AUDIO selected. Start
            // this independent UI test in VIDEO so it exercises a real mode change.
            app.store.defaultOptions=previousOptions.copy(mode=MediaMode.VIDEO, height=0, container="mp4", scheduledAt=0)
            app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
            waitForLabel("İndir")
            val field=nodes().first { it.className?.toString()=="android.widget.EditText" }
            assertTrue(field.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,
                android.os.Bundle().apply { putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"https://example.org/video") }))
            // A complete pasted URL now opens configuration without a second tap.
            waitForLabel("İndirmeyi ayarla")
            for (label in listOf("Video", "Ses", "Altyazı", "Biçim ve kalite", "İptal", "İndir")) {
                assertTrue("Initial download control is visible: $label", waitForLabel(label).isVisibleToUser)
            }
            assertFalse(nodes().any { it.text?.toString() == "Özel yt-dlp seçenekleri" && it.isVisibleToUser })
            assertFalse(nodes().any { it.text?.toString() == "Kalite" && it.isVisibleToUser })
            captureUi("configure-before-metadata")
            clickLabel("Biçim ve kalite")
            clickLabel("Kalite");clickLabel("720p");waitForLabel("720p")
            clickLabel("Dosya biçimi");clickLabel("MKV");waitForLabel("MKV")
            clickLabel("Ses");waitForLabel("Ses biçimi")
            captureUi("audio-configuration")
            clickLabel("Altyazı");waitForLabel("Altyazı biçimi")
            assertFalse(nodes().any { it.text?.toString() == "Ses biçimi" && it.isVisibleToUser })
            captureUi("subtitle-configuration")
            clickLabel("Gelişmiş seçenekler")
            scrollToLabel("Dosya adı · isteğe bağlı")
            assertTrue(waitForLabel("İndir").isVisibleToUser)
            assertTrue(waitForLabel("İptal").isVisibleToUser)
            captureUi("advanced-configuration")
            if (InstrumentationRegistry.getArguments().getString("checkDownloadSheetIme") == "true") {
                checkDownloadSheetKeyboard("Dosya adı · isteğe bağlı")
            }
            clickLabel("İptal")
            if (InstrumentationRegistry.getArguments().getString("onlyDownloadSheet") == "true") return
            openBulk()
            clickLabel("Komutlar");waitForLabel("yt-dlp seçenekleri")
            captureUi("command-templates")
            clickLabel("Günlük");waitForLabel("Günlük kaynağı")
            captureUi("task-logs")
            app.store.themeMode="light"
            app.startActivity(android.content.Intent(app,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
            waitForLabel("İndir")
            captureUi("light-home")
        } finally {
            app.store.showMediaPreview=previousPreview;app.store.configureBeforeDownload=previousConfigure
            app.store.themeMode=previousTheme;app.store.defaultOptions=previousOptions
            app.store.language=previousLanguage
        }
    }

    private fun checkDownloadSheetKeyboard(editorLabel: String) {
        val automation = instrumentation.uiAutomation
        val service = automation.serviceInfo
        val previousFlags = service.flags
        service.flags = previousFlags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        automation.serviceInfo = service
        val inputMethod = android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD
        val application = android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION
        try {
            val editor = nodes().firstOrNull {
                matchesLabel(it, editorLabel) && it.isEditable && it.isVisibleToUser
            } ?: waitForLabel(editorLabel)
            val bounds = android.graphics.Rect().also(editor::getBoundsInScreen)
            assertFalse("The filename field must have a visible touch area", bounds.isEmpty)
            val downTime = android.os.SystemClock.uptimeMillis()
            for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
                val event = android.view.MotionEvent.obtain(
                    downTime, android.os.SystemClock.uptimeMillis(), action,
                    bounds.exactCenterX(), bounds.exactCenterY(), 0,
                )
                try {
                    event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                    assertTrue(automation.injectInputEvent(event, true))
                } finally {
                    event.recycle()
                }
            }
            val deadline = android.os.SystemClock.uptimeMillis() + 8_000
            val labels = listOf("İptal", "İndir")
            var settled = 0
            while (android.os.SystemClock.uptimeMillis() < deadline) {
                val windows = automation.windows
                val keyboard = windows.firstOrNull { it.type == inputMethod }
                val keyboardBounds = keyboard?.let { android.graphics.Rect().also(it::getBoundsInScreen) }
                val controls = windows.filter { it.type == application }.firstNotNullOfOrNull { window ->
                    val windowNodes = nodes(window.root)
                    val buttons = labels.mapNotNull { label ->
                        val labelNode = windowNodes.firstOrNull { matchesLabel(it, label) && it.isVisibleToUser }
                        generateSequence(labelNode) { it.parent }.firstOrNull { it.isClickable && it.isVisibleToUser }
                    }
                    buttons.takeIf { it.size == labels.size }
                }
                val clear = keyboardBounds != null && !keyboardBounds.isEmpty && controls != null && controls.all {
                    val control = android.graphics.Rect().also(it::getBoundsInScreen)
                    !control.isEmpty && !android.graphics.Rect.intersects(control, keyboardBounds)
                }
                settled = if (clear) settled + 1 else 0
                if (settled >= 3) {
                    captureUi("advanced-keyboard")
                    return
                }
                android.os.SystemClock.sleep(100)
            }
            captureUi("advanced-keyboard-missing-footer")
            error("The open keyboard obscured the download footer, or no IME window was detected")
        } finally {
            if (automation.windows.any { it.type == inputMethod }) {
                instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            }
            service.flags = previousFlags
            automation.serviceInfo = service
        }
    }
}

package space.zenithw.app

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.io.path.createTempDirectory

fun main() {
    check(DownloadPolicy.archiveSkipped("[download] LAqBFGH1r_c: has already been recorded in the archive"))
    check(!DownloadPolicy.archiveSkipped("[download] Destination: example.mp4"))
    check(!DownloadPolicy.archiveSkipped("title: has already been recorded in the archive"))

    var count=0
    fun expect(condition: Boolean) { check(condition); count++ }
    val p=DownloadPolicy
    expect(p.thumbnailPlan("AUDIO","webm","opus",true,false,"jpg").embed)
    expect(p.thumbnailPlan("VIDEO","mp4","wav",true,false,"jpg").embed)
    expect(p.thumbnailPlan("VIDEO","mkv","opus",true,false,"jpg").embed)
    val wav=p.thumbnailPlan("AUDIO","mp4","wav",true,false,"jpg")
    expect(!wav.embed && wav.write && wav.note!=null)
    val webm=p.thumbnailPlan("VIDEO","webm","m4a",true,false,"jpg")
    expect(!webm.embed && webm.write && webm.note!=null)
    expect(!p.thumbnailPlan("SUBTITLES","mp4","m4a",true,false,"jpg").embed)
    expect(p.thumbnailPlan("AUDIO","mp4","opus",true,false,"webp").convert=="jpg")
    expect(p.thumbnailPlan("AUDIO","mp4","opus",true,true,"png").convert=="png")
    expect(p.thumbnailPlan("AUDIO","mp4","m4a",false,false,"jpg").convert==null)
    val arguments=p.ariaArguments(4,0,100,"/private/with space/cert.pem")
    expect(arguments.contains("-x4 -s4"))
    expect(arguments.contains("--max-tries=1"))
    expect(arguments.contains("--timeout=20"))
    expect(arguments.contains("--max-overall-download-limit=100K"))
    expect(arguments.contains("--ca-certificate='/private/with space/cert.pem'"))
    expect(p.isAriaDownloadFailure("ERROR: aria2c exited with code 19"))
    expect(p.isAriaDownloadFailure("ERROR: aria2c not found"))
    expect(!p.isAriaDownloadFailure("ERROR: Sign in to confirm you're not a bot"))
    expect(!p.isAriaDownloadFailure("ERROR: Unable to embed using ffprobe & ffmpeg"))
    expect(!p.isAriaDownloadFailure("ERROR: HTTP Error 403: Forbidden"))
    for(name in listOf("session.txt", "source-info.json", ".source-info.json", ".source-capture.json", ".zenith-owned",
        "video.mp4.aria2", "video.mp4.part", "video.temp.mp4", "video.part.mp4", "video.ytdl", "video.bin")) {
        expect(!p.isPublicOutput(name))
    }
    for(name in listOf("video.mp4", "audio.opus", "cover.jpg", "subtitles.tr.srt", ".hidden.mp4",
        "... [123].mp4", "x.part.2 [id].mp4", "x.temp.2 [id].mp4", "segment.ts", "audio.aac")) {
        expect(p.isPublicOutput(name))
    }
    expect(p.isExpectedOutput("segment.ts", "VIDEO", true))
    expect(p.isExpectedOutput("audio.aac", "AUDIO", true))
    expect(!p.isExpectedOutput("segment.ts.part", "VIDEO", true))
    val output = createTempDirectory("zenith-output-check").toFile()
    try {
        fun create(name: String, contents: String) = File(output, name).apply { writeText(contents) }
        expect(!p.hasRecoveryCopy(output))
        create("session.txt", "private")
        create(".source-info.json", "private")
        create(".source-capture.json", "private")
        create(".zenith-owned", "private")
        expect(!p.hasRecoveryCopy(output))
        val interrupted = create("video.mp4.part", "partial")
        val incomplete = create("video.temp.mp4", "partial conversion")
        val unknown = create("private-extension.bin", "new user output")
        expect(p.hasRecoveryCopy(output))
        val collision = create("ZenithW .hidden.mp4", "already present")
        create(".hidden.mp4", "dotted video")
        create(".hidden.jpg", "sidecar")
        create("... [123].mp4", "punctuation")
        create("ordinary.mp4", "existing output")
        create("video.part.mp4", "explicitly finalized")
        create("zero-byte.mp4", "")
        val longName = ".a" + "ç".repeat(124)
        create(longName + "1.mp4", "long first")
        create(longName + "2.mp4", "long second")
        fun normalize(finalized: Set<String> = emptySet()) = p.normalizeOutputs(output, finalized) { source, target ->
            // Android rename replaces the reservation atomically. Use the equivalent NIO operation on Windows.
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            true
        }
        val normalized = normalize(setOf("video.part.mp4", "video.mp4.part", ".source-capture.json"))
        expect(normalized.size == 8)
        expect(normalized.none { it.name.startsWith(".") || it.name.toByteArray().size > 255 })
        expect(normalized.any { it.readText() == "punctuation" })
        val media = normalized.single { it.readText() == "dotted video" }
        val sidecar = normalized.single { it.readText() == "sidecar" }
        expect(media.nameWithoutExtension == sidecar.nameWithoutExtension)
        expect(File(output, collision.name).readText() == "already present")
        expect(normalized.any { it.readText() == "explicitly finalized" })
        expect(normalized.count { it.readText().startsWith("long ") } == 2)
        expect(normalize().toSet() == normalized.toSet())
        expect(interrupted.readText() == "partial" && incomplete.readText() == "partial conversion")
        expect(unknown.readText() == "new user output")
    } finally {
        output.deleteRecursively()
    }
    val mergeDirectory = createTempDirectory("zenith-merge-evidence").toFile()
    try {
        val streams = setOf("episode.f137.mp4", "episode.f140-dash.m4a")
        streams.forEach { File(mergeDirectory, it).writeText("merge stream") }
        val missingFinal = mapOf("episode.mp4" to streams)
        val failedMerge = p.outputEvidence(mergeDirectory, streams, missingFinal, keepOriginal = true)
        expect(failedMerge.finalNames.isEmpty())
        expect(failedMerge.excludedNames == streams)
        expect(p.normalizeOutputs(mergeDirectory, excludedNames = failedMerge.excludedNames).isEmpty())
        expect(p.hasRecoveryCopy(mergeDirectory))
        expect(streams.all { File(mergeDirectory, it).readText() == "merge stream" })

        File(mergeDirectory, "episode.mp4").writeText("finished")
        File(mergeDirectory, "other.f137.mp4").writeText("legitimate custom name")
        File(mergeDirectory, "cover.jpg").writeText("custom sidecar")
        val goodMerge = p.outputEvidence(mergeDirectory, streams, missingFinal, keepOriginal = false)
        expect(goodMerge.finalNames == setOf("episode.mp4"))
        expect(goodMerge.excludedNames == streams)
        expect(p.normalizeOutputs(mergeDirectory, excludedNames = streams).map { it.name }.toSet() ==
            setOf("episode.mp4", "other.f137.mp4", "cover.jpg"))
        val explicitKeep = p.outputEvidence(mergeDirectory, streams, missingFinal, keepOriginal = true)
        expect(explicitKeep.excludedNames.isEmpty())
        val overlappingFinal = p.outputEvidence(mergeDirectory, streams, missingFinal + ("episode.f137.mp4" to emptySet<String>()),
            keepOriginal = false)
        expect(overlappingFinal.excludedNames == setOf("episode.f140-dash.m4a"))
        val noEvidence = p.outputEvidence(mergeDirectory, emptySet(), emptyMap(), keepOriginal = false)
        expect(noEvidence.excludedNames.isEmpty())
        expect(p.isExpectedOutput("other.f137.mp4", "VIDEO", false))
        expect(p.isExpectedOutput("cover.jpg", "VIDEO", true))
        expect(!p.isExpectedOutput("cover.jpg", "VIDEO", false))
        expect(!p.isPublicOutput(p.OUTPUT_EXCLUSIONS) && !p.isPublicOutput(p.STAGED_OUTPUT_EXCLUSIONS))
        expect(p.keepOriginalOutputs(false, listOf("--no-keep-video", "-k")))
        expect(!p.keepOriginalOutputs(true, listOf("--keep-video", "--no-keep-video")))
        expect(p.keepOriginalOutputs(true, listOf("--write-thumbnail")))
    } finally {
        mergeDirectory.deleteRecursively()
    }
    expect(p.progressDetail(-1f,-1,"[youtube] extracting")=="Bağlantı ve medya hazırlanıyor")
    expect(p.progressDetail(99f,10,"[EmbedThumbnail] Embedding")== "Kapak görseli gömülüyor")
    expect(p.thumbnailWarning("[EmbedThumbnail] There aren't any thumbnails to embed")!=null)
    expect(p.thumbnailWarning("[EmbedThumbnail] Embedding thumbnail in file")==null)
    expect(p.failureDetail("ERROR: Unable to embed using ffprobe & ffmpeg").startsWith("Kapak gömülemedi"))
    expect(!p.isExpectedOutput("cover.jpg", "SUBTITLES", false))
    expect(p.isExpectedOutput("video.en.vtt", "SUBTITLES", false))
    expect(!p.isExpectedOutput("video.en.vtt.part", "SUBTITLES", false))
    expect(p.isExpectedOutput("video.mp4", "VIDEO", false))
    expect(!p.isExpectedOutput("video.en.vtt", "VIDEO", false))
    expect(p.subtitleWarning("[info] There are no subtitles for the requested languages") != null)
    expect(p.subtitleWarning("WARNING: Unable to download video subtitles for 'en': HTTP Error 429")?.contains("HTTP 429") == true)
    expect(p.failureDetail(RecoveryFailure(RecoveryKind.SUBTITLE, 429)).startsWith("HTTP 429"))
    println("$count focused policy checks passed")
}

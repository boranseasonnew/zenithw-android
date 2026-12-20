package space.zenithw.app

fun main() {
    var count=0
    fun expect(value: Boolean) { check(value);count++ }
    fun rejects(block: ()->Unit) { expect(runCatching(block).isFailure) }
    expect(InspectionPolicy.downloadPreviewWaitMillis(35_000L, 10_000L) == 2_500L)
    expect(InspectionPolicy.downloadPreviewWaitMillis(35_000L, 34_000L) == 1_000L)
    expect(InspectionPolicy.downloadPreviewWaitMillis(35_000L, 35_001L) == 0L)
    expect(InspectionPolicy.downloadPreviewWaitMillis(35_000L, 11_000L, 10_000L) == 1_500L)
    expect(InspectionPolicy.downloadPreviewWaitMillis(35_000L, 13_000L, 10_000L) == 0L)
    expect(InspectionPolicy.downloadPreviewWaitMillis(11_100L, 11_000L, 10_000L) == 100L)
    expect(InspectionPolicy.FOREGROUND_PING_MS in 1L until 110_000L)
    expect(InspectionPolicy.maintenance(true, false) == InspectionPolicy.Maintenance.WARM)
    expect(InspectionPolicy.maintenance(false, false) == InspectionPolicy.Maintenance.WAIT)
    expect(InspectionPolicy.maintenance(false, true) == InspectionPolicy.Maintenance.RELEASE)
    expect(InspectionPolicy.maintenance(true, true) == InspectionPolicy.Maintenance.RELEASE)
    expect(InspectionPolicy.socketTimeout(false)==8)
    expect(!InspectionPolicy.shouldProbeWorker(lastReply=500L, now=110_499L))
    expect(InspectionPolicy.shouldProbeWorker(lastReply=500L, now=110_500L))
    expect(InspectionPolicy.remainingMillis(deadline=35_000L, now=29_000L)==6_000L)
    expect(InspectionPolicy.remainingMillis(deadline=35_000L, now=36_000L)==0L)
    expect(InspectionPolicy.totalTimeoutMillis(false)<InspectionPolicy.totalTimeoutMillis(true))
    expect(!InspectionPolicy.shouldCheckUpdate(false,true,10000,9000,24))
    expect(InspectionPolicy.shouldCheckUpdate(true,false,10000,9000,24))
    expect(InspectionPolicy.shouldCheckUpdate(false,true,86400001,1,24))
    expect(!InspectionPolicy.shouldCheckUpdate(false,false,86400001,1,24))
    expect(InspectionPolicy.shouldCheckUpdate(false,true,10,100,24))
    expect(InspectionPolicy.section("","")==null)
    expect(InspectionPolicy.section("1:02.5","2:00",150)=="*62.5-120.0")
    expect(InspectionPolicy.section("30","")=="*30.0-inf")
    expect(InspectionPolicy.section("","40")=="*0.0-40.0")
    rejects { InspectionPolicy.section("60","30") }
    rejects { InspectionPolicy.section("1:99","2:00") }
    rejects { InspectionPolicy.section("-1","10") }
    rejects { InspectionPolicy.section("100","120",90) }
    rejects { InspectionPolicy.section("0","120",90) }
    rejects { InspectionPolicy.section("NaN","10") }
    rejects { InspectionPolicy.section("9".repeat(400),"") }
    expect(InspectionPolicy.literalFilename("100% music")=="100%% music.%(ext)s")
    rejects { InspectionPolicy.literalFilename("../elsewhere") }
    rejects { InspectionPolicy.literalFilename("hidden\\path") }
    rejects { InspectionPolicy.literalFilename("a\nname") }
    rejects { InspectionPolicy.literalFilename("界".repeat(80)) }
    println("$count inspection and clip policy checks passed")
}

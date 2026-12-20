@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package space.zenithw.app

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.outlined.*
import space.zenithw.app.icons.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import space.zenithw.app.icons.ContentPaste
import space.zenithw.app.icons.ExpandLess
import space.zenithw.app.icons.ExpandMore
import space.zenithw.app.icons.FileDownload
import space.zenithw.app.icons.Link
import space.zenithw.app.icons.OpenInNew

internal val LocalAnimations=compositionLocalOf { true }
private val CardShape=RoundedCornerShape(22.dp)

@Composable fun ZenithApp(model: ZenithViewModel,onDownload: (DownloadOptions)->Unit,onQueuedDownload: ()->Unit={}) {
    val screen by model.screen.collectAsStateWithLifecycle()
    val base=LocalContext.current
    val configuration=LocalConfiguration.current
    val localized=remember(base,configuration,screen.language) { AppLanguage.context(base,screen.language) }
    CompositionLocalProvider(LocalAnimations provides screen.animations,LocalAppContext provides localized,LocalConfiguration provides localized.resources.configuration) {
        ZenithContent(model,onDownload,onQueuedDownload)
    }
}

@Composable private fun ZenithContent(model: ZenithViewModel,onDownload: (DownloadOptions)->Unit,onQueuedDownload: ()->Unit) {
    val texts=LocalAppContext.current
    val screen by model.screen.collectAsStateWithLifecycle()
    val jobs by model.jobs.collectAsStateWithLifecycle()
    val engine by model.engine.collectAsStateWithLifecycle()
    var cookies by rememberSaveable { mutableStateOf(false) }
    var newCookie by rememberSaveable { mutableStateOf(false) }
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val pageStates=rememberSaveableStateHolder()
    fun finishInput() { focus.clearFocus(force=true);keyboard?.hide() }
    fun navigate(page: Int) { finishInput();model.tab(page) }
    BackHandler(screen.tab!=0 && screen.preview==null) { navigate(0) }
    val snackbar=remember { SnackbarHostState() }
    val context=LocalContext.current
    val cookieBrowser=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        model.refreshProfiles()
        if(result.resultCode==android.app.Activity.RESULT_OK) result.data?.getStringExtra("profileId")?.let(model::cookie)
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::importCookies)
    }
    // Also cover navigation initiated by a share intent or a queued download.
    LaunchedEffect(screen.tab) { finishInput() }
    LaunchedEffect(screen.preview?.url) { finishInput() }
    LaunchedEffect(screen.message) {
        screen.message?.let { snackbar.showSnackbar(AppLanguage.message(texts,it)); model.dismissMessage() }
    }
    val wide=LocalConfiguration.current.screenWidthDp>=840
    val active=jobs.count { it.state in setOf(JobState.QUEUED,JobState.RUNNING,JobState.SAVING) }
    var menu by rememberSaveable { mutableStateOf(false) }
    val destinations=listOf(
        Triple(0,Icons.Outlined.Home,R.string.workspace_home),
        Triple(1,Icons.Outlined.FileDownload,R.string.downloads),
        Triple(4,Icons.Outlined.Terminal,R.string.terminal_workspace),
        Triple(5,Icons.Outlined.Build,R.string.feature_tools),
        Triple(2,Icons.Outlined.Settings,R.string.settings))
    fun select(id:Int) {
        menu=false
        if(screen.tab==id) return
        if(id==1) { finishInput(); model.library(active==0 && jobs.none { it.state==JobState.PAUSED }) } else navigate(id)
    }
    if(menu) ModalBottomSheet(onDismissRequest={ menu=false }) {
        destinations.filter { it.first==4 || it.first==5 }.forEach { (id,icon,label) ->
            ListItem(headlineContent={ Text(texts.getString(label)) },leadingContent={ Icon(icon,null) },
                modifier=Modifier.clickable { select(id) })
        }
        ListItem(headlineContent={ Text(texts.getString(R.string.connect_session)) },leadingContent={ Icon(Icons.Outlined.Lock,null) },
            modifier=Modifier.clickable { menu=false;cookies=true })
    }
    Scaffold(containerColor=Ink,snackbarHost={ SnackbarHost(snackbar) },topBar={
        if(!wide && !WindowInsets.isImeVisible && screen.tab in listOf(0,1,4)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start=18.dp,end=6.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Text(texts.getString(destinations.first { it.first==screen.tab }.third),
                    Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(screen.tab==0) IconButton(onClick={ finishInput();cookies=true }) {
                    Icon(Icons.Outlined.Lock,texts.getString(R.string.connect_session),
                        tint=if(screen.cookieId!=null) MaterialTheme.colorScheme.primary else Muted)
                }
                IconButton(onClick={ select(2) }) {
                    Icon(Icons.Outlined.Settings,texts.getString(R.string.settings))
                }
            }
        }
    },bottomBar={
        if(!wide && !WindowInsets.isImeVisible) NavigationBar(containerColor=Panel) {
            (destinations.take(2)+Triple(-1,Icons.Outlined.MoreVert,R.string.nav_more)).forEach { (id,icon,label) ->
                NavigationBarItem(selected=if(id<0) screen.tab==4 || screen.tab==5 else screen.tab==id,
                    onClick={ if(id<0) { finishInput();menu=true } else select(id) },
                    icon={ BadgedBox(badge={ if(id==1 && active>0) Badge { Text(active.toString()) } }) { Icon(icon,null) } },
                    label={ Text(texts.getString(label),maxLines=1,overflow=TextOverflow.Ellipsis) })
            }
        }
    }) { padding ->
        Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            if(wide) Column(Modifier.width(220.dp).padding(horizontal=12.dp,vertical=16.dp).verticalScroll(rememberScrollState())) {
                ZenithBrand()
                destinations.forEach { (id,icon,label) ->
                    NavigationDrawerItem(label={ Text(texts.getString(label)) },icon={ Icon(icon,null) },
                        selected=screen.tab==id,onClick={ select(id) })
                }
            }
            AnimatedContent(screen.tab,transitionSpec={
                if(!screen.animations) (EnterTransition.None togetherWith ExitTransition.None).using(null)
                else (fadeIn(tween(170))+slideInHorizontally(tween(190)) { 24 }) togetherWith fadeOut(tween(100))
            },label="workspace-page") { page ->
                pageStates.SaveableStateProvider(page) {
                    var placed by remember { mutableStateOf(false) }
                    Box(Modifier.fillMaxSize().onGloballyPositioned {
                        if(!placed && page==screen.tab) {
                            placed=true
                            finishInput()
                        }
                    }) {
                        when(page) {
                            0 -> HomeScreen(screen,jobs,wide,{ model.url(it);model.analyze() },model::prepareLink,model::inputUrl,model::analyze,{ cookies=true },model::cancel,model::retry) { job ->
                                runCatching { openFiles(context,job.files,false) }.onFailure { model.showMessage(texts.getString(R.string.no_opener)) }
                            }
                            1 -> LibraryScreen(model,jobs,screen.showHistory) { job,share ->
                                runCatching { openFiles(context,job.files,share) }.onFailure { model.showMessage(texts.getString(R.string.no_opener)) }
                            }
                            3 -> AboutScreen { navigate(2) }
                            4 -> TerminalWorkspace(model,screen,onQueuedDownload)
                            5 -> ToolsScreen(model)
                            else -> SettingsHub(model,screen,engine,{ cookies=true }, { navigate(5) })
                        }
                    }
                }
            }
        }
    }
    if(screen.playlistEntries.isNotEmpty()) PlaylistSelectionSheet(screen.playlistEntries,model::dismissPlaylist,submitting=screen.submitting) { indices -> onQueuedDownload();model.enqueuePlaylist(indices) }
    val panelId=screen.analysisId
    key(screen.panelId) { screen.preview?.let { DownloadSheet(it,model.cookieHostFor(it.url, screen),
        smartSuggestion(model.app.store,it,model.app.store.defaultOptions),model::downloadChoices,{ model.dismissPreview(panelId) },onDownload,model::loadPlaylist,submitting=screen.submitting,
        analyzing=screen.analyzing,analysisError=screen.analysisError,onRefreshInfo=model::refreshInfo,onCancelAnalysis=model::cancelAnalysis,
        inspectSlow=screen.inspectSlow,onRendered={ event -> model.analysisRendered(panelId,event) },
        onSaveProfile={ options -> if(!model.app.store.saveSourceProfile(it.url,options)) model.showMessage(texts.getString(R.string.profile_limit)) },smartSuggested=model.app.store.smartEnabled && model.app.store.sourceProfile(it.url)!=null,lastUsed=model.app.store.defaultOptions) } }
    screen.duplicate?.let { existing ->
        AlertDialog(onDismissRequest={ model.resolveDuplicate(false) },title={ Text(texts.getString(R.string.feature_duplicate)) },
            text={ Text(existing.title) },confirmButton={ Column {
                TextButton(onClick={ runCatching { openFiles(context,existing.files,false) }.onFailure { model.showMessage(texts.getString(R.string.feature_file_error)) } }) { Text(texts.getString(R.string.open)) }
                TextButton(onClick={ model.resolveDuplicate(true) }) { Text(texts.getString(R.string.feature_another_copy)) }
            } },dismissButton={ TextButton(onClick={ model.resolveDuplicate(false) }) { Text(texts.getString(R.string.feature_skip)) } })
    }
    screen.importPreview?.let { imported ->
        AlertDialog(onDismissRequest={ model.acceptImport(false) },title={ Text(texts.getString(R.string.feature_import_txt)) },
            text={ Column { Text(texts.getString(R.string.feature_import_preview));Text("${imported.links.size} / ${imported.invalid} / ${imported.duplicates}")
                Text(imported.links.take(5).joinToString("\n") { android.net.Uri.parse(it).host.orEmpty() }) } },
            confirmButton={ TextButton(onClick={ model.acceptImport(true) }) { Text(texts.getString(R.string.feature_accept)) } },
            dismissButton={ TextButton(onClick={ model.acceptImport(false) }) { Text(texts.getString(R.string.cancel_download)) } })
    }
    if(cookies) ProfileSheet(screen.profiles,screen.cookieId,{ cookies=false },
        { model.cookie(it); cookies=false },model::removeProfile,
        { cookies=false; newCookie=true },
        { cookies=false; importer.launch(arrayOf("text/plain","application/octet-stream")) })
    if(newCookie) CookieUrlDialog({ newCookie=false }) { url ->
        newCookie=false
        cookieBrowser.launch(Intent(context,CookieBrowserActivity::class.java).putExtra("url",url))
    }
}

@Composable private fun ZenithBrand() {
    Row(Modifier.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
        Image(androidx.compose.ui.res.painterResource(R.drawable.zenithw),null,Modifier.size(30.dp))
        Text("Zenith",Modifier.padding(start=10.dp),style=MaterialTheme.typography.titleLarge)
    }
}

@Composable internal fun MediaTile(job: DownloadJob,modifier: Modifier,localOnly:Boolean=true,actions:@Composable RowScope.()->Unit) {
    Box(modifier.clip(RoundedCornerShape(18.dp))) {
        JobCover(job,Modifier.matchParentSize(),localOnly)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            listOf(Color.Black.copy(alpha=.84f),Color.Black.copy(alpha=.22f),Color.Black.copy(alpha=.72f)))))
        Column(Modifier.padding(14.dp)) {
            Text(job.title,color=Color.White,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)
            Text(SourceIdentity.platform(job.url),color=Color.White,style=MaterialTheme.typography.labelSmall,maxLines=1)
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(8.dp),verticalAlignment=Alignment.CenterVertically) {
            val detail=listOfNotNull(job.durationSeconds.takeIf { it>0 }?.let { mediaDuration(it.toLong()) },
                if(job.progressKnown && job.state!=JobState.COMPLETED) "${job.progress.toInt()}%" else null,
                job.totalBytes.takeIf { it>0 }?.let(::mediaSize)).joinToString(" · ")
            Text(detail,Modifier.weight(1f).padding(start=6.dp),color=Color.White,style=MaterialTheme.typography.labelMedium,maxLines=1)
            actions()
        }
        if(job.state==JobState.RUNNING && job.progressKnown)
            LinearProgressIndicator(progress={ job.progress/100f },modifier=Modifier.fillMaxWidth().align(Alignment.BottomCenter))
    }
}

@Composable private fun HomeScreen(screen: ScreenState,jobs: List<DownloadJob>,wide:Boolean,onRepeat:(String)->Unit,
    prepareLink: ()->Unit,onUrl: (String)->Unit,onAnalyze: ()->Unit,onCookies: ()->Unit,onCancel: (String)->Unit,
    onRetry: (DownloadJob)->Unit,onOpen: (DownloadJob)->Unit) {
    val texts=LocalAppContext.current
    val clipboard=LocalClipboardManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    fun analyze() { keyboard?.hide();onAnalyze() }
    val current=homeDownloadJob(jobs,screen.homeJobId)
    val recent=remember(jobs,current?.id) {
        jobs.filter { it.state==JobState.COMPLETED && it.files.isNotEmpty() && it.id!=current?.id }
            .sortedByDescending { it.createdAt }.take(48)
    }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp)) {
        if(!wide && !WindowInsets.isImeVisible) {
            Text("Zenith",Modifier.fillMaxWidth().padding(top=if(LocalConfiguration.current.screenHeightDp>=680) 68.dp else 28.dp,bottom=28.dp),
                textAlign=androidx.compose.ui.text.style.TextAlign.Center,style=MaterialTheme.typography.displaySmall)
        }
        OutlinedTextField(
            value=screen.url,onValueChange=onUrl,
            placeholder={ Text(texts.getString(R.string.seal_video_link),color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis) },
            modifier=Modifier.fillMaxWidth().onFocusChanged { if(it.isFocused) prepareLink() },
            singleLine=true,shape=CircleShape,
            leadingIcon=if(wide) ({ IconButton(onClick=onCookies) {
                Icon(Icons.Outlined.Lock,texts.getString(R.string.connect_session))
            } }) else null,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri,imeAction=ImeAction.Go),
            keyboardActions=KeyboardActions(onGo={ if(screen.url.isNotBlank() && !screen.playlistLoading) analyze() }),
            colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=MaterialTheme.colorScheme.primary,unfocusedBorderColor=Hairline),
            trailingIcon={
                Row(Modifier.padding(end=4.dp),verticalAlignment=Alignment.CenterVertically) {
                    if(screen.url.isNotEmpty()) IconButton(onClick={ onUrl("") }) {
                        Icon(Icons.Outlined.Close,texts.getString(R.string.clear_link))
                    } else IconButton(onClick={ clipboard.getText()?.text?.takeIf(String::isNotBlank)?.let(onUrl) }) {
                        Icon(Icons.Outlined.ContentPaste,texts.getString(R.string.paste))
                    }
                    FilledIconButton(onClick=::analyze,enabled=screen.url.isNotBlank() && !screen.playlistLoading,
                        colors=IconButtonDefaults.filledIconButtonColors(disabledContainerColor=MaterialTheme.colorScheme.primaryContainer,
                            disabledContentColor=MaterialTheme.colorScheme.onPrimaryContainer)) {
                        Icon(Icons.Outlined.FileDownload,texts.getString(R.string.download))
                    }
                }
            })
        if(recent.isNotEmpty() || current!=null)
            Text(texts.getString(R.string.recent_downloads),Modifier.padding(top=22.dp),style=MaterialTheme.typography.titleMedium)
        LazyVerticalGrid(if(wide) GridCells.Adaptive(264.dp) else GridCells.Fixed(1),Modifier.weight(1f).fillMaxWidth(),
            contentPadding=PaddingValues(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            current?.let { job ->
                item(key=job.id,span={ GridItemSpan(maxLineSpan) }) {
                    HomeDownloadCard(job,{ onCancel(job.id) },{ onRetry(job) },{ onOpen(job) })
                }
            }
            items(recent,key={ it.id }) { job ->
                if(!wide) Surface(onClick={ onOpen(job) },shape=RoundedCornerShape(18.dp),color=Panel) {
                    Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
                        JobCover(job,Modifier.width(84.dp).height(60.dp).clip(RoundedCornerShape(10.dp)),localOnly=true)
                        Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                            Text(job.title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
                            Text(listOfNotNull(texts.getString(jobStateResource(job.state)),
                                job.totalBytes.takeIf { it>0 }?.let(::mediaSize)).joinToString(" · "),
                                style=MaterialTheme.typography.bodySmall,color=Success,maxLines=1)
                        }
                        IconButton(onClick={ onRepeat(job.url) }) {
                            Icon(Icons.Outlined.FileDownload,texts.getString(R.string.download),tint=Muted)
                        }
                    }
                } else MediaTile(job,Modifier.fillMaxWidth().aspectRatio(1.92f).clickable { onOpen(job) }) {
                    FilledTonalIconButton(onClick={ onOpen(job) },shape=RoundedCornerShape(16.dp)) {
                        Icon(if(job.options.mode==MediaMode.AUDIO) Icons.Outlined.MusicNote else Icons.Outlined.Movie,texts.getString(R.string.open))
                    }
                    FilledTonalIconButton(onClick={ onRepeat(job.url) },shape=RoundedCornerShape(16.dp)) {
                        Icon(Icons.Outlined.FileDownload,texts.getString(R.string.download))
                    }
                }
            }
        }
    }
}

@Composable private fun DownloadsScreen(jobs: List<DownloadJob>,onCancel: (String)->Unit,
    onRetry: (DownloadJob)->Unit,initialHistory: Boolean=false,onOpen: (DownloadJob,Boolean)->Unit) {
    val texts=LocalAppContext.current
    var history by rememberSaveable(initialHistory) { mutableStateOf(initialHistory) }
    val visible=jobs.filter { (it.state in setOf(JobState.COMPLETED,JobState.FAILED,JobState.CANCELLED,JobState.SKIPPED))==history }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item { Choices(listOf("queue" to texts.getString(R.string.queue_filter),"history" to texts.getString(R.string.history_filter)),if(history) "history" else "queue") { history=it=="history" } }
        item {
            Text(texts.getString(R.string.files),style=MaterialTheme.typography.headlineMedium,modifier=Modifier.padding(top=12.dp))
        }
        if(visible.isEmpty()) item {
            Surface(color=Panel,shape=CardShape,modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(28.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.FileDownload,null,tint=Muted,modifier=Modifier.size(34.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(texts.getString(if(history) R.string.empty_files else R.string.empty_queue),style=MaterialTheme.typography.titleMedium)
                }
            }
        }
        items(visible,key={ it.id }) { job ->
            Surface(color=Panel,shape=CardShape,modifier=Modifier.fillMaxWidth(),border=BorderStroke(1.dp,Hairline.copy(alpha=.7f))) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        JobCover(job,Modifier.size(width=112.dp,height=70.dp).clip(RoundedCornerShape(14.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(job.title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)
                            val format=if(job.options.mode==MediaMode.AUDIO) job.options.audioFormat else job.options.container
                            Text(AppLanguage.message(texts,job.options.mode.label)+" · "+format.uppercase(),color=Muted,
                                style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(top=4.dp))
                            Text(listOfNotNull(job.durationSeconds.takeIf { it>0 }?.let { mediaDuration(it.toLong()) },
                                job.totalBytes.takeIf { it>0 }?.let(::mediaSize)).joinToString(" · "),color=Muted,style=MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(15.dp))
                    Text(AppLanguage.message(texts,job.detail),color=if(job.state==JobState.COMPLETED) Success else Muted,style=MaterialTheme.typography.bodyMedium)
                    if(job.state in listOf(JobState.QUEUED,JobState.RUNNING,JobState.SAVING)) {
                        Spacer(Modifier.height(12.dp))
                        if(!job.progressKnown || job.state!=JobState.RUNNING)
                            LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),color=Silver,trackColor=Hairline)
                        else LinearProgressIndicator(progress={ job.progress/100f },
                            modifier=Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),color=Silver,trackColor=Hairline)
                        if(job.progressKnown) Text("${job.progress.toInt()}%",color=Muted,style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(top=7.dp))
                    TextButton(onClick={ onCancel(job.id) }) { Text(texts.getString(R.string.cancel_download),color=Muted) }
                    }
                    job.notes.forEach { Text(AppLanguage.message(texts,it),color=Muted,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(top=10.dp)) }
                    if(job.files.isNotEmpty()) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick={ onOpen(job,false) }) { Icon(Icons.Outlined.OpenInNew,null,Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(texts.getString(R.string.open)) }
                        TextButton(onClick={ onOpen(job,true) }) { Icon(Icons.Outlined.Share,null,Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(texts.getString(R.string.share)) }
                    }
                    if(job.state in listOf(JobState.FAILED,JobState.CANCELLED,JobState.SKIPPED)) TextButton(onClick={ onRetry(job) }) { Text(texts.getString(R.string.retry)) }
                }
            }
        }
    }
}

@Composable fun OptionSwitch(title: String,subtitle: String="",value: Boolean,onChange: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=58.dp).toggleable(value=value,role=Role.Switch,onValueChange=onChange).padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end=12.dp)) {
            Text(AppLanguage.message(LocalAppContext.current,title),style=MaterialTheme.typography.bodyLarge)
            if(subtitle.isNotBlank()) Text(AppLanguage.message(LocalAppContext.current,subtitle),color=Muted,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(top=3.dp))
        }
        Switch(value,onCheckedChange=null)
    }
}
@Composable fun Choices(items: List<Pair<String,String>>,selected: String,onSelect: (String)->Unit) {
    FlowRow(modifier=Modifier.selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        items.forEach { (value,label) ->
            val active=selected==value
            val target=if(active) MaterialTheme.colorScheme.primary else PanelRaised
            val color=if(LocalAnimations.current) animateColorAsState(target,tween(160),label="choice").value else target
            Surface(modifier=Modifier.clip(RoundedCornerShape(14.dp)).selectable(selected=active,role=Role.RadioButton,onClick={ onSelect(value) }),
                color=color,shape=RoundedCornerShape(14.dp),border=BorderStroke(1.dp,if(active) MaterialTheme.colorScheme.primary else Hairline)) {
                Row(Modifier.heightIn(min=48.dp).padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    if(active) Icon(Icons.Outlined.Check,null,Modifier.size(16.dp),tint=MaterialTheme.colorScheme.onPrimary)
                    Text(AppLanguage.message(LocalAppContext.current,label),color=if(active) MaterialTheme.colorScheme.onPrimary else Silver,style=MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
@Composable fun OptionPicker(title: String,items: List<Pair<String,String>>,selected: String,onSelect: (String)->Unit) {
    val texts=LocalAppContext.current
    var expanded by remember { mutableStateOf(false) }
    val label=items.firstOrNull { it.first==selected }?.second ?: selected
    ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={ expanded=it }) {
        OutlinedTextField(value=AppLanguage.message(texts,label),onValueChange={},readOnly=true,singleLine=true,
            label={ Text(AppLanguage.message(texts,title)) },
            trailingIcon={ ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier=Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape=RoundedCornerShape(16.dp))
        ExposedDropdownMenu(expanded=expanded,onDismissRequest={ expanded=false },containerColor=PanelRaised) {
            items.forEach { (value,name) ->
                DropdownMenuItem(text={ Text(AppLanguage.message(texts,name)) },
                    modifier=Modifier.semantics { this.selected=value==selected },
                    trailingIcon={ if(value==selected) Icon(Icons.Outlined.Check,null,tint=Silver) },
                    onClick={ expanded=false;onSelect(value) })
            }
        }
    }
}
@Composable fun ExpandableSection(title: String,summary: String,content: @Composable ColumnScope.()->Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val motion=LocalAnimations.current
    val size=if(motion) Modifier.animateContentSize(tween(180)) else Modifier
    Column(Modifier.fillMaxWidth().then(size).clip(RoundedCornerShape(20.dp)).background(PanelRaised)) {
        Row(Modifier.fillMaxWidth().clickable { expanded=!expanded }.padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(AppLanguage.message(LocalAppContext.current,title),style=MaterialTheme.typography.titleMedium)
                Text(summary,color=Muted,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(top=3.dp))
            }
            Icon(if(expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,null,tint=Muted)
        }
        AnimatedVisibility(expanded,
            enter=if(motion) fadeIn(tween(160))+expandVertically(tween(200)) else EnterTransition.None,
            exit=if(motion) fadeOut(tween(120))+shrinkVertically(tween(180)) else ExitTransition.None) {
            Column(Modifier.padding(start=18.dp,end=18.dp,bottom=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
        }
    }
}
@Composable fun CompactField(label: String,value: String,onChange: (String)->Unit,numeric: Boolean=false) {
    OutlinedTextField(value,onChange,label={ Text(label) },modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=if(numeric) KeyboardType.Number else KeyboardType.Text))
}
internal fun openFiles(context: android.content.Context,files: List<String>,share: Boolean) {
    require(files.isNotEmpty())
    val texts=AppLanguage.context(context)
    val uris=files.map(Uri::parse)
    val intent=if(share && uris.size>1)
        Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM,ArrayList(uris))
    else if(share) Intent(Intent.ACTION_SEND).setType(context.contentResolver.getType(uris.first()) ?: "*/*").putExtra(Intent.EXTRA_STREAM,uris.first())
    else Intent(Intent.ACTION_VIEW).setDataAndType(uris.first(),context.contentResolver.getType(uris.first()) ?: "*/*")
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData=ClipData.newUri(context.contentResolver,"ZenithW files",uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    context.startActivity(if(share) Intent.createChooser(intent,texts.getString(R.string.share_files)) else intent)
}

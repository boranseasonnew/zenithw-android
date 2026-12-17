@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package space.zenithw.app

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
    Scaffold(containerColor=Ink,snackbarHost={ SnackbarHost(snackbar) },topBar={
        WorkspaceHeader(screen.tab,jobs.count { it.state in setOf(JobState.QUEUED,JobState.RUNNING,JobState.SAVING) },
            { navigate(0) },{ finishInput();model.library(it) },{ navigate(2) },{ navigate(4) })
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).navigationBarsPadding().imePadding()) {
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
                            0 -> HomeScreen(screen,jobs,model::prepareLink,model::inputUrl,model::analyze,{ cookies=true },model::cancel,model::retry) { job ->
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
    key(panelId) { screen.preview?.let { DownloadSheet(it,model.cookieHostFor(it.url, screen),
        smartSuggestion(model.app.store,it,model.app.store.defaultOptions),model::downloadChoices,{ model.dismissPreview(panelId) },onDownload,model::loadPlaylist,submitting=screen.submitting,
        analyzing=screen.analyzing,analysisError=screen.analysisError,onRefreshInfo=model::refreshInfo,onCancelAnalysis=model::cancelAnalysis,
        inspectSlow=screen.inspectSlow,onRendered={ event -> model.analysisRendered(panelId,event) },
        onSaveProfile={ options -> model.app.store.saveSourceProfile(it.url,options) },smartSuggested=model.app.store.smartEnabled && model.app.store.sourceProfile(it.url)!=null,lastUsed=model.app.store.defaultOptions) } }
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

@Composable private fun HomeScreen(screen: ScreenState,jobs: List<DownloadJob>,
    prepareLink: ()->Unit,onUrl: (String)->Unit,onAnalyze: ()->Unit,onCookies: ()->Unit,onCancel: (String)->Unit,
    onRetry: (DownloadJob)->Unit,onOpen: (DownloadJob)->Unit) {
    val texts=LocalAppContext.current
    val clipboard=LocalClipboardManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    fun analyze() { keyboard?.hide();onAnalyze() }
    val current=homeDownloadJob(jobs,screen.homeJobId)
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp,vertical=12.dp)) {
        LazyColumn(
            modifier=Modifier.weight(1f),
            verticalArrangement=Arrangement.spacedBy(16.dp,Alignment.Bottom),
            contentPadding=PaddingValues(bottom=12.dp),
        ) {
            current?.let { job ->
                item(key=job.id) {
                    HomeDownloadCard(job,{ onCancel(job.id) },{ onRetry(job) },{ onOpen(job) })
                }
            }
        }
        OutlinedTextField(
            value=screen.url,
            onValueChange=onUrl,
            placeholder={ Text("https://…",color=Muted) },
            label={ Text(texts.getString(R.string.seal_video_link)) },
            modifier=Modifier.fillMaxWidth().onFocusChanged { if(it.isFocused) prepareLink() },
            singleLine=true,
            shape=RoundedCornerShape(20.dp),
            leadingIcon={ Icon(Icons.Outlined.Link,null,tint=Muted) },
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri,imeAction=ImeAction.Go),
            keyboardActions=KeyboardActions(onGo={ if(screen.url.isNotBlank() && !screen.playlistLoading) analyze() }),
            colors=OutlinedTextFieldDefaults.colors(
                focusedContainerColor=Panel,
                unfocusedContainerColor=Panel,
                focusedBorderColor=MaterialTheme.colorScheme.primary,
                unfocusedBorderColor=Hairline,
            ),
            trailingIcon={
                if(screen.url.isNotEmpty()) {
                    IconButton(onClick={ onUrl("") }) {
                        Icon(Icons.Outlined.Close,texts.getString(R.string.clear_link))
                    }
                }
            },
        )
        Row(
            modifier=Modifier.fillMaxWidth().padding(top=12.dp),
            horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.End),
            verticalAlignment=Alignment.CenterVertically,
        ) {
            IconButton(onClick=onCookies,modifier=Modifier.size(48.dp)) {
                Icon(
                    Icons.Outlined.Lock,
                    texts.getString(R.string.connect_session),
                    tint=if(screen.cookieId!=null) Silver else Muted,
                )
            }
            OutlinedButton(
                onClick={ clipboard.getText()?.text?.takeIf(String::isNotBlank)?.let(onUrl) },
                modifier=Modifier.weight(1f,fill=false).heightIn(min=48.dp),
                shape=RoundedCornerShape(14.dp),
                border=BorderStroke(1.dp,Hairline),
                colors=ButtonDefaults.outlinedButtonColors(containerColor=PanelRaised,contentColor=Silver),
                contentPadding=PaddingValues(horizontal=12.dp,vertical=8.dp),
            ) {
                Icon(Icons.Outlined.ContentPaste,null,Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(texts.getString(R.string.paste),maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            FilledIconButton(
                onClick=::analyze,
                enabled=screen.url.isNotBlank() && !screen.playlistLoading,
                modifier=Modifier.size(48.dp),
                shape=RoundedCornerShape(14.dp),
                colors=IconButtonDefaults.filledIconButtonColors(
                    containerColor=MaterialTheme.colorScheme.primary,
                    contentColor=MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor=Panel,
                    disabledContentColor=Muted.copy(alpha=.65f),
                ),
            ) {
                Icon(Icons.Outlined.FileDownload,texts.getString(R.string.download),Modifier.size(24.dp))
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

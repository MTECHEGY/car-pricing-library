package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.DownloadListener
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.export.MTechFileExporter
import com.example.ui.theme.MTechCyan
import com.example.ui.theme.MTechGold
import com.example.ui.theme.MTechGoldDark
import com.example.ui.theme.MTechNavy
import com.example.ui.theme.MTechNavyDeep
import com.example.ui.theme.MTechNavyLight
import kotlinx.coroutines.launch

private const val MTECH_ASSET_URL = "file:///android_asset/mtech.html"

private const val DOWNLOAD_BRIDGE_JS = """
(function() {
  if (window.__mtechAndroidHooked) return;
  window.__mtechAndroidHooked = true;
  var origClick = HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click = function() {
    try {
      var href = this.getAttribute('href') || this.href || '';
      var dl = this.getAttribute('download') || '';
      if (dl && (href.indexOf('blob:') === 0 || href.indexOf('data:') === 0)) {
        if (href.indexOf('data:') === 0 && window.MTechAndroid) {
          window.MTechAndroid.onDataUrlExport(href, dl, '');
          return;
        }
        if (href.indexOf('blob:') === 0 && window.MTechAndroid) {
          fetch(href).then(function(r) { return r.blob(); }).then(function(blob) {
            var reader = new FileReader();
            reader.onloadend = function() {
              if (reader.result) {
                window.MTechAndroid.onDataUrlExport(String(reader.result), dl, blob.type || '');
              }
            };
            reader.readAsDataURL(blob);
          }).catch(function() { origClick.call(this); }.bind(this));
          return;
        }
      }
    } catch (e) {}
    return origClick.call(this);
  };
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MTechScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val msgSavedOk = stringResource(R.string.msg_saved_ok)
    val msgSavedFail = stringResource(R.string.msg_saved_fail)
    val msgShareFail = stringResource(R.string.msg_share_fail)
    val shareHtmlTitle = stringResource(R.string.share_chooser_title)
    val sharePdfTitle = stringResource(R.string.share_pdf_chooser_title)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri: Uri? ->
        if (uri != null) {
            isExporting = true
            scope.launch {
                val res = MTechFileExporter.copyAssetHtmlToUri(context, uri)
                isExporting = false
                snackbarHostState.showSnackbar(if (res.isSuccess) msgSavedOk else msgSavedFail)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileCallback = null
    }

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    fun shareAssetHtml() {
        if (isExporting) return
        isExporting = true
        scope.launch {
            val res = MTechFileExporter.prepareAssetShareIntent(context, shareHtmlTitle)
            isExporting = false
            res.onSuccess { intent ->
                runCatching { context.startActivity(intent) }
                    .onFailure { snackbarHostState.showSnackbar(msgShareFail) }
            }.onFailure {
                snackbarHostState.showSnackbar(msgShareFail)
            }
        }
    }

    fun handleDataUrlExport(dataUrl: String, fileName: String, mime: String) {
        scope.launch {
            val chooser = if (mime.contains("pdf", true) || fileName.endsWith(".pdf", true)) {
                sharePdfTitle
            } else {
                shareHtmlTitle
            }
            val res = MTechFileExporter.prepareDataUrlShareIntent(
                context = context,
                dataUrl = dataUrl,
                rawFileName = fileName,
                fallbackMime = mime.ifBlank { "application/octet-stream" },
                chooserTitle = chooser
            )
            res.onSuccess { intent ->
                runCatching { context.startActivity(intent) }
                    .onFailure { snackbarHostState.showSnackbar(msgShareFail) }
            }.onFailure {
                snackbarHostState.showSnackbar(msgShareFail)
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                MTechTopBar(
                    isExporting = isExporting,
                    onSaveClick = { createDocumentLauncher.launch(MTechFileExporter.ASSET_HTML_NAME) },
                    onShareClick = { shareAssetHtml() },
                    onReloadClick = {
                        isLoading = true
                        webViewRef?.loadUrl(MTECH_ASSET_URL)
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedVisibility(visible = isLoading && loadProgress < 100) {
                    LinearProgressIndicator(
                        progress = { (loadProgress.coerceIn(5, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MTechCyan,
                        trackColor = MTechNavyLight
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("mtech_webview"),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    builtInZoomControls = false
                                    displayZoomControls = false
                                    allowFileAccess = false
                                    allowContentAccess = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                }

                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onDataUrlExport(
                                            dataUrl: String,
                                            fileName: String,
                                            mime: String
                                        ) {
                                            handleDataUrlExport(dataUrl, fileName, mime)
                                        }
                                    },
                                    "MTechAndroid"
                                )

                                setDownloadListener(DownloadListener { url, _, _, mimeType, _ ->
                                    when {
                                        url.startsWith("data:") -> {
                                            handleDataUrlExport(url, "mtech-report", mimeType)
                                        }
                                        url.startsWith("http://") || url.startsWith("https://") -> {
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }
                                    }
                                })

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                        if (newProgress >= 100) isLoading = false
                                    }

                                    override fun onShowFileChooser(
                                        webView: WebView?,
                                        filePathCallback: ValueCallback<Array<Uri>>?,
                                        fileChooserParams: FileChooserParams?
                                    ): Boolean {
                                        pendingFileCallback?.onReceiveValue(null)
                                        pendingFileCallback = filePathCallback
                                        return runCatching {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                            true
                                        }.getOrElse {
                                            pendingFileCallback?.onReceiveValue(null)
                                            pendingFileCallback = null
                                            false
                                        }
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: Bitmap?
                                    ) {
                                        isLoading = true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoading = false
                                        canGoBack = view?.canGoBack() == true
                                        view?.evaluateJavascript(DOWNLOAD_BRIDGE_JS, null)
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val target = request?.url ?: return false
                                        val scheme = target.scheme.orEmpty()
                                        return if (scheme == "file" && target.toString().startsWith("file:///android_asset/")) {
                                            false
                                        } else {
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, target))
                                            }
                                            true
                                        }
                                    }
                                }

                                loadUrl(MTECH_ASSET_URL)
                                webViewRef = this
                            }
                        }
                    )

                    if (isLoading && loadProgress < 35) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MTechNavy)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.msg_loading),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MTechNavy
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MTechTopBar(
    isExporting: Boolean,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onReloadClick: () -> Unit
) {
    Surface(
        shadowElevation = 6.dp,
        color = MTechNavy
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(MTechNavyDeep, MTechNavy, MTechNavyLight)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mtech_launcher_fg_1797710708669),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MTechCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Button(
                        onClick = onSaveClick,
                        enabled = !isExporting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MTechGold,
                            contentColor = MTechGoldDark
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_html_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MTechGoldDark
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.save_html_desc),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_save_html),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = onShareClick,
                        enabled = !isExporting,
                        modifier = Modifier.testTag("share_html_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.share_html_desc),
                            tint = MTechCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    IconButton(
                        onClick = onReloadClick,
                        modifier = Modifier.testTag("reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.reload_desc),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

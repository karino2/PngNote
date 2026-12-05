package io.github.karino2.pngnote

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.IconToggleButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import io.github.karino2.fastfile.FastFile
import io.github.karino2.pngnote.book.Book
import io.github.karino2.pngnote.book.BookIO
import io.github.karino2.pngnote.book.PageInfo
import io.github.karino2.pngnote.ui.BitmapBackend
import io.github.karino2.pngnote.ui.PngPageView
import io.github.karino2.pngnote.ui.theme.PngNoteTheme
import java.io.File
import kotlin.concurrent.withLock
import kotlin.math.min


class BookActivity : ComponentActivity() {
    companion object {
        val bitmapLock = java.util.concurrent.locks.ReentrantLock()
    }
    private lateinit var dirUrl : Uri
    private var initialPageIdx = 0

    private val bookDir by lazy {
        FastFile.fromTreeUri(this, dirUrl)
    }

    private val bookIO by lazy { BookIO(contentResolver) }

    private var _book : Book? = null
    set(newbook) {
        field = newbook
        pageNum.value = newbook?.pageNum ?: 0
    }

    private val book : Book
    get() {
        _book?.let { return it }
        bookIO.loadBook(bookDir).also {
            _book = it
            return it
        }
    }

    private val backend = BitmapBackend()

    private val pageInfoState = mutableStateOf(PageInfo(initialPageIdx, false))

    private val pageNum = mutableStateOf(0)

    private fun updatePageInfo(newpinfo: PageInfo) {
        if(pageInfoState.value == newpinfo)
            return

        pageInfoState.value = newpinfo
        val bmp = bookIO.loadBitmapOrNull(book, newpinfo) ?: return backend.clear()
        backend.setupNewBitmap(bmp)
    }


    private fun share() {
        val bitmap = backend.bitmap ?: return
        val path = File.createTempFile("share", ".png", cacheDir)
        path.outputStream().use {
            bitmapLock.withLock {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            it.flush()
        }
        val u = FileProvider.getUriForFile(this, applicationContext.packageName+".provider", path)
        shareImageUri(u)
    }


    /**
     * Shares the PNG image from Uri.
     * @param uri Uri of image to share.
     */
    private fun shareImageUri(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND)
        intent.putExtra(Intent.EXTRA_STREAM, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.type = "image/png"
        startActivity(intent)
    }

    private fun gotoFirstPage() {
        updatePageInfo(PageInfo(0, false))
    }

    private fun gotoLastPage() {
        updatePageInfo(PageInfo(pageNum.value-1, false))
    }

    private fun gotoPrevPage() {
        if (pageInfoState.value.idx >= 1) {
            updatePageInfo(pageInfoState.value.copy(idx = pageInfoState.value.idx-1))
        }
    }

    private fun gotoNextPage() {
        val newPageIdx = pageInfoState.value.idx + 1
        if (newPageIdx < pageNum.value && !(newPageIdx+1 == pageNum.value && pageInfoState.value.shift)) {
            updatePageInfo(pageInfoState.value.copy(idx = newPageIdx))
        }
    }

    private fun gotoGridPage() {
        Intent(this, PageGridActivity::class.java).also {
            it.data = dirUrl
            startActivity(it)
        }
    }

    var finishListener : ()->Unit = {}

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.let {
            handlePageIdxArg(it)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        intent?.let {
            dirUrl = it.data!!

            handlePageIdxArg(it)
        }

        setContent {
            PngNoteTheme {
                // A surface container using the 'background' color from the theme
                Surface(color = MaterialTheme.colors.background) {
                    Column {
                        TopAppBar(title={
                            Row(modifier=Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                                IconToggleButton(checked = pageInfoState.value.shift, onCheckedChange= {
                                    val newpinfo = if(it) {
                                        pageInfoState.value.copy(shift=true)
                                    } else {
                                        // 解除時は（あれば）次のページへ
                                        val newidx = min(pageInfoState.value.idx+1, pageNum.value-1)
                                        pageInfoState.value.copy(shift=false, idx = newidx)
                                    }
                                    updatePageInfo(newpinfo)
                                }) {
                                    val iconId = if (pageInfoState.value.shift) R.drawable.baseline_shift_half else R.drawable.outline_shift_half
                                    Icon(
                                        painter = painterResource(id = iconId),
                                        contentDescription = "Shift Half",
                                        tint = Color.Unspecified
                                    )
                                }
                                IconButton(onClick= { gotoGridPage() }) {
                                    Icon(painter = painterResource(id = R.drawable.baseline_grid_view), contentDescription="Grid")
                                }
                                IconButton(modifier=Modifier.size(24.dp), onClick={ gotoFirstPage() }, enabled= !pageInfoState.value.isFirstPage) {
                                    Icon(painter = painterResource(id = R.drawable.outline_first_page), contentDescription = "First Page")
                                }
                                IconButton(modifier=Modifier.size(24.dp), onClick={ gotoPrevPage() }, enabled= !pageInfoState.value.isFirstPage) {
                                    Icon(painter = painterResource(id = R.drawable.baseline_chevron_left), contentDescription = "Prev Page")
                                }
                                val pidx = pageInfoState.value.idx + 1
                                val pnum = pageNum.value
                                if (pageInfoState.value.shift)
                                {
                                    Text("$pidx.5/$pnum")
                                }
                                else
                                {
                                    Text("$pidx/$pnum")
                                }

                                val lastPage = pidx == pageNum.value || (pidx+1 == pageNum.value && pageInfoState.value.shift)
                                IconButton(modifier=Modifier.size(24.dp), onClick={ gotoNextPage() }, enabled=!lastPage) {
                                    Icon(painter = painterResource(id = R.drawable.baseline_chevron_right), contentDescription = "Next Page")
                                }
                                IconButton(modifier=Modifier.size(24.dp), onClick={ gotoLastPage() }, enabled=!lastPage) {
                                    Icon(painter = painterResource(id = R.drawable.outline_last_page), contentDescription = "Last Page")
                                }

                                IconButton(onClick={ share() }, enabled = true) {
                                    Icon(imageVector = Icons.Default.Share, contentDescription = "Share")
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                finishListener()
                                finish()
                            }) {
                                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                            }
                        })
                        BoxWithConstraints {
                            AndroidView(modifier = Modifier.size(maxWidth, maxHeight),
                                factory = {context->
                                    val initBmp = bookIO.loadBitmapOrNull(book, pageInfoState.value)
                                    val bgBmp = bookIO.loadBgOrNull(book)
                                    initBmp?.let { backend.setupNewBitmap(it) }
                                    PngPageView(context, backend,initBmp, bgBmp, initialPageIdx).apply {
                                        clipToOutline = true
                                        onNextPageListener = { gotoNextPage() }
                                        onPrevPageListener = { gotoPrevPage() }
                                    }
                                },
                                update = {
                                    it.onPageIdx(pageInfoState.value)
                                }
                            )
                        }

                    }
                }
            }
        }
    }

    private fun handlePageIdxArg(intent: Intent) {
        val argPageIdx = intent.getIntExtra("PAGE_IDX", -1)
        if (argPageIdx != -1) {
            initialPageIdx = argPageIdx
        }
    }
}


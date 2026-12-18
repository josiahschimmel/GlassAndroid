package com.nuvio.tv.core.image

import coil3.ImageLoader
import coil3.request.ImageRequest
import com.nuvio.tv.NuvioApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Detached requests can otherwise finish after navigation and refill the cleared memory cache.
internal fun ImageLoader.prefetchForScreen(scope: CoroutineScope, request: ImageRequest) {
    val application = request.context.applicationContext as? NuvioApplication
    if (application?.homePerformance?.trimForPlayback == true) {
        scope.launch { execute(request) }
    } else {
        enqueue(request)
    }
}

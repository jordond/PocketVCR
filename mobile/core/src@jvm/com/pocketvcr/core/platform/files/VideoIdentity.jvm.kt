package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoIdentity

internal actual fun platformVideoIdentity(): VideoIdentity = OwnKeyVideoIdentity

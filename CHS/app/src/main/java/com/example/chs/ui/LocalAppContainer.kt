package com.example.chs.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.chs.di.AppContainer

/** Containerul de dependente, disponibil oricarui ecran (ex: starea dispozitivului in dialoguri). */
val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("LocalAppContainer nu a fost furnizat")
}

package com.leo.subtrackbh.data.sync

import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore

/** Returns the single Firestore database registered for the SubTrack BH project. */
internal fun subTrackFirestore(): FirebaseFirestore =
    FirebaseFirestore.getInstance(FirebaseApp.getInstance(), "subtrackbh")

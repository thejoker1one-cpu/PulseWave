package com.example.musicplayer.domain.model

/**
 * Real genre & mood categories used for online catalog filtering and search.
 * Contains no fake tracks or demo artist charts.
 */
object CatalogGenres {
    val all: List<GenreCategory> = listOf(
        GenreCategory("electronic", "Electronic", 0xFF00ACC1, 0xFF004D40, isMood = false),
        GenreCategory("hip_hop", "Hip-Hop/Rap", 0xFFFF6D00, 0xFFBF360C, isMood = false),
        GenreCategory("pop", "Pop", 0xFFE91E63, 0xFF880E4F, isMood = false),
        GenreCategory("rock", "Rock", 0xFFC62828, 0xFF3E2723, isMood = false),
        GenreCategory("rnb", "R&B/Soul", 0xFF8E24AA, 0xFF4A148C, isMood = false),
        GenreCategory("house", "House", 0xFF1ED760, 0xFF0B5D2A, isMood = false),
        GenreCategory("ambient", "Ambient", 0xFF3949AB, 0xFF1A237E, isMood = false),
        GenreCategory("jazz", "Jazz", 0xFF1E88E5, 0xFF0D47A1, isMood = false),
        GenreCategory("classical", "Classical", 0xFF6D4C41, 0xFF3E2723, isMood = false),
        GenreCategory("lo_fi", "Lo-Fi", 0xFF26A69A, 0xFF1B5E20, isMood = false),
        GenreCategory("chill", "Chill", 0xFF00BFA5, 0xFF004D40, isMood = true),
        GenreCategory("workout", "Workout", 0xFF43A047, 0xFF1B5E20, isMood = true),
        GenreCategory("focus", "Focus", 0xFF5C6BC0, 0xFF1A237E, isMood = true),
        GenreCategory("sad", "Acoustic", 0xFF546E7A, 0xFF263238, isMood = true)
    )
}

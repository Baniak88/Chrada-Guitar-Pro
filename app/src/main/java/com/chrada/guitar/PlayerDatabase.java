package com.chrada.guitar;

import android.content.Context;

import androidx.room.Dao;
import androidx.room.Database;
import androidx.room.Entity;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.util.List;

@Database(entities = {PlayerDatabase.Score.class, PlayerDatabase.Favorite.class},
        version = 1, exportSchema = false)
public abstract class PlayerDatabase extends RoomDatabase {
    private static volatile PlayerDatabase instance;

    static PlayerDatabase get(Context context) {
        if (instance != null) return instance;
        synchronized (PlayerDatabase.class) {
            if (instance == null) {
                instance = Room.databaseBuilder(context.getApplicationContext(),
                        PlayerDatabase.class, "chrada-player.db").build();
            }
            return instance;
        }
    }

    abstract PlayerDao player();

    @Entity(tableName = "exercise_scores", primaryKeys = {"lesson", "exercise"})
    public static final class Score {
        public final int lesson;
        public final int exercise;
        public final int percent;

        public Score(int lesson, int exercise, int percent) {
            this.lesson = lesson;
            this.exercise = exercise;
            this.percent = percent;
        }
    }

    @Entity(tableName = "favorite_chords", primaryKeys = {"root", "quality"})
    public static final class Favorite {
        public final int root;
        public final int quality;

        public Favorite(int root, int quality) {
            this.root = root;
            this.quality = quality;
        }
    }

    @Dao
    public interface PlayerDao {
        @Query("SELECT percent FROM exercise_scores WHERE lesson = :lesson AND exercise = :exercise")
        Integer score(int lesson, int exercise);

        @Insert(onConflict = OnConflictStrategy.IGNORE)
        void insertScore(Score score);

        @Query("UPDATE exercise_scores SET percent = MAX(percent, :percent) WHERE lesson = :lesson AND exercise = :exercise")
        void updateScore(int lesson, int exercise, int percent);

        @Query("SELECT * FROM favorite_chords ORDER BY root, quality")
        List<Favorite> favorites();

        @Insert(onConflict = OnConflictStrategy.IGNORE)
        void addFavorite(Favorite favorite);

        @Query("DELETE FROM favorite_chords WHERE root = :root AND quality = :quality")
        void removeFavorite(int root, int quality);
    }
}

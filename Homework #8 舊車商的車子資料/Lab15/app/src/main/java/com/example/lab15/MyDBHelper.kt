package com.example.lab15

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class MyDBHelper (
    context: Context,
    name: String = DB_NAME,
    factory: SQLiteDatabase.CursorFactory? = null,
    version: Int = VERSION
) : SQLiteOpenHelper(context, name, factory, version) {
    companion object {
        private const val DB_NAME = "carDatabase" // 資料庫名稱
        private const val VERSION = 2 // 資料庫版本
    }

    override fun onCreate(db: SQLiteDatabase) {
        // 建立 carTable 資料表，包含廠牌(Primary Key, Not Null)、車型(Not Null)、年份(Not Null)、價格(Not Null)
        db.execSQL("CREATE TABLE carTable(brand text PRIMARY KEY NOT NULL, model text NOT NULL, year integer NOT NULL, price integer NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS carTable")
        onCreate(db)
    }
}

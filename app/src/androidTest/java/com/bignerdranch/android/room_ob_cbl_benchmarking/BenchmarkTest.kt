package com.bignerdranch.android.room_ob_cbl_benchmarking

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bignerdranch.android.room_ob_cbl_benchmarking.database.database_setup.ObjectBoxProvider
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

import com.bignerdranch.android.room_ob_cbl_benchmarking.database.database_setup.CouchbaseLiteProvider

// logcat filer "DB_BENCHMARK"
// Run with ".\gradlew.bat :app:connectedDebugAndroidTest" in terminal for debug build
// Run with ".\gradlew.bat :app:connectedBenchmarkAndroidTest" in terminal for benhcmark build
@RunWith(AndroidJUnit4::class)
class BenchmarkTest {

    @Test
    fun runBenchmarks() = runBlocking {

        val context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        val application = InstrumentationRegistry
            .getInstrumentation()
            .targetContext
            .applicationContext as Application

/*
// Room: flagged pilot configurations
        val roomRunner = Room_FlaggedPilot_BenchmarkRunner(application)
        roomRunner.runBenchmarking_Room()

// ObjectBox: flagged pilot configurations
        ObjectBoxProvider.init(application)
        val obRunner = ObjectBox_FlaggedPilot_BenchmarkRunner(application)
        obRunner.runBenchmarking_ObjectBox()


// Couchbase Lite: flagged pilot configurations
        CouchbaseLiteProvider.init(application)
        val cblRunner = CouchbaseLite_FlaggedPilot_BenchmarkRunner(application)
        cblRunner.runBenchmarking_CBL()
 */

//        CouchbaseLiteProvider.init(application)
//        val cblRunner = CouchbaseLite_BenchmarkRunner_1(application)
//        cblRunner.runBenchmarking_CBL_1()


/*
        // Room benchmark
        val roomRunner = Room_BenchmarkRunner(application)
        roomRunner.runBenchmarking_Room()

        // OB benchmark
        ObjectBoxProvider.init(application)
        val obRunner = ObjectBox_BenchmarkRunner_1(application)
        obRunner.runBenchmarking_ObjectBox()
*/
        // CouchbaseLite
        CouchbaseLiteProvider.init(application)
        val cblRunner = CouchbaseLite_BenchmarkRunner_1(application)
        cblRunner.runBenchmarking_CBL()









}
}
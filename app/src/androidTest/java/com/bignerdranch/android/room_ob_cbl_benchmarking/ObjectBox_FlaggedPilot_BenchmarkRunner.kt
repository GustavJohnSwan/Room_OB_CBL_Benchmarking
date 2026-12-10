package com.bignerdranch.android.room_ob_cbl_benchmarking

import android.app.Application
import android.util.Log
import com.bignerdranch.android.room_ob_cbl_benchmarking.buisness_logic.OB_ViewModel
import com.bignerdranch.android.room_ob_cbl_benchmarking.buisness_logic.DAO.OB_DAO
import com.bignerdranch.android.room_ob_cbl_benchmarking.database.database_setup.ObjectBoxProvider
import java.io.File

class ObjectBox_FlaggedPilot_BenchmarkRunner(
    private val application: Application
) {

    private var store = ObjectBoxProvider.get()
    private val obViewModel = OB_ViewModel(application)
    private var ob_DAO = OB_DAO(store)

    private var iterPos = 0
    private var repPos = 0
    private var timingCollector: TimingCollector? = null

    private suspend fun <T> benchmark(
        name: String,
        operation: suspend () -> T
    ): T {
        val start = System.nanoTime()
        val result = operation()
        val elapsed = System.nanoTime() - start

        val collector = timingCollector
        if (collector != null) {
            collector.store(iterPos, repPos, elapsed)
            iterPos++
        }

        return result
    }

    private suspend fun iteratorFunction(
        benchmarkType: Int,
        datasetVariants: List<Int>
    ) {

        lateinit var query: suspend () -> Unit
        val prepare: suspend () -> Unit

        when (benchmarkType) {

            // Q2: Find entries in a date range
            2 -> {
                prepare = {
                    val arguments2 =
                        obViewModel.findEntriesInDateRangeBenchmarking_ObjectBox()

                    query = {
                        ob_DAO.findEntriesInDateRange(
                            arguments2[0],
                            arguments2[1]
                        )
                    }
                }
            }

            // Q4: Find entries with a specific reminder
            4 -> {
                prepare = {
                    val arguments5 =
                        obViewModel.findEntriesWithSpecificReminderBenchmarking_ObjectBox()

                    query = {
                        ob_DAO.findEntriesWithSpecificReminder(arguments5)
                    }
                }
            }

            // Q5: Find entries with recurrence
            5 -> {
                prepare = {
                    query = {
                        ob_DAO.findEntriesWithRecurrance()
                    }
                }
            }

            // Q7: Find entries with null reminder and non-null repeat
            7 -> {
                prepare = {
                    val arguments7 =
                        obViewModel.findEntriesReminderNullRepeatNotNullLimitOffsetBenchmarking_ObjectBox()

                    query = {
                        ob_DAO.findEntriesReminderNullRepeatNotNullLimitOffset(
                            arguments7[0],
                            arguments7[1]
                        )
                    }
                }
            }

            // Q8: Count entries by repeat type
            8 -> {
                prepare = {
                    query = {
                        ob_DAO.countEntriesByRepeatType()
                    }
                }
            }

            // Q9: Find earliest/latest event times in range with reminder
            9 -> {
                prepare = {
                    val arguments9 =
                        obViewModel.findEarliestLatestEventTimesInRangeWithReminderBenchmarking_ObjectBox()

                    query = {
                        ob_DAO.findEarliestLatestEventTimesInRangeWithReminder(
                            arguments9[0],
                            arguments9[1],
                            arguments9[2]
                        )
                    }
                }
            }

            // Q10: Find entries containing text after a specified time
            10 -> {
                prepare = {
                    val arguments10 =
                        obViewModel.findEntriesContainsSpecificTextTimeIsLaterThanSpecifiedTimeBenchmarking_ObjectBox()

                    val textFragment10 = arguments10[0] as String
                    val timeFloor10 = arguments10[1] as Int

                    query = {
                        ob_DAO.findEntriesContainsSpecificTextTimeIsLaterThanSpecifiedTime(
                            textFragment10,
                            timeFloor10
                        )
                    }
                }
            }

            else -> error("Unknown benchmark type: $benchmarkType")
        }

        for (i in datasetVariants) {

            val l: Int? = null

            val iterations = 500
            val repetitions = 10

            val pilotTimings = TimingCollector(iterations, repetitions)
            timingCollector = pilotTimings
            repPos = 0

            for (x in 1..repetitions) {

                obViewModel.createFreshDatabase_ObjectBox()
                store = ObjectBoxProvider.get()
                ob_DAO = OB_DAO(store)

                obViewModel.insertDataSet_ObjectBox(i)

                prepare()

                iterPos = 0

                for (y in 1..(iterations + (l ?: 0))) {

                    if (l != null) {
                        if (y > l) {
                            benchmark(
                                "ObjectBox: query=$benchmarkType | datasetVariant=$i"
                            ) {
                                query()
                            }
                        } else {
                            query()
                        }
                    } else {
                        benchmark(
                            "ObjectBox: query=$benchmarkType | datasetVariant=$i"
                        ) {
                            query()
                        }
                    }
                }

                repPos++
            }

            timingCollector = null

            val directory = File(
                checkNotNull(application.getExternalFilesDir(null)),
                "benchmark_results"
            )
            check(directory.isDirectory || directory.mkdirs())

            val mode = if (l == null) "Pilot" else "Production"

            val file = File(
                directory,
                "ObjectBox_Query${benchmarkType}_${mode}_variant${i}_warmup${l ?: 0}_${System.currentTimeMillis()}.tsv"
            )

            pilotTimings.saveTsv(file)

            Log.d("BENCHMARK_FILE", "Saved: ${file.absolutePath}")
        }
    }

    suspend fun runBenchmarking_ObjectBox() {

        // Q2: 1,000, 10,000 and 100,000 entries
        iteratorFunction(2, listOf(2, 3, 5))

        // Q4: 10,000 and 100,000 entries
        iteratorFunction(4, listOf(3, 5))

        // Q5: 100 entries
        iteratorFunction(5, listOf(1))

        // Q7: 100 and 1,000 entries
        iteratorFunction(7, listOf(1, 2))

        // Q8: 100 entries
        iteratorFunction(8, listOf(1))

        // Q9: 1,000 entries
        iteratorFunction(9, listOf(2))

        // Q10: 1,000 entries
        iteratorFunction(10, listOf(2))
    }
}
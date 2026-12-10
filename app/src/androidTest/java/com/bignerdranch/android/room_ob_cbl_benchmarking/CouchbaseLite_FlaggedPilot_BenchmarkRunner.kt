package com.bignerdranch.android.room_ob_cbl_benchmarking

import android.app.Application
import android.util.Log
import com.bignerdranch.android.room_ob_cbl_benchmarking.buisness_logic.CBL_ViewModel
import com.bignerdranch.android.room_ob_cbl_benchmarking.buisness_logic.DAO.CBL_DAO
import java.io.File

class CouchbaseLite_FlaggedPilot_BenchmarkRunner(
    private val application: Application
) {

    private val cblViewModel = CBL_ViewModel(application)
    private var cbl_DAO = CBL_DAO()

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

            // Q1: Find entries on a specific date
            1 -> {
                prepare = {
                    val date =
                        cblViewModel.findEntriesInSpecificDateBenchmarking_CouchbaseLite()

                    query = {
                        cbl_DAO.findDocumentsInSpecificDate(date)
                    }
                }
            }

            // Q3: Find next entries
            3 -> {
                prepare = {
                    val arguments3 =
                        cblViewModel.findNextEntriesBenchmarking_CouchbaseLite()

                    val startDate = arguments3[0] as String
                    val endDate = arguments3[1] as String
                    val amount = arguments3[2] as Int

                    query = {
                        cbl_DAO.findNextDocument(
                            startDate,
                            endDate,
                            amount
                        )
                    }
                }
            }

            // Q6: Find entries in range with reminder and either repeat type
            6 -> {
                prepare = {
                    val arguments6 =
                        cblViewModel.findEntriesInDateRangeReminderRepeat1OrRepeat2Benchmarking_CouchbaseLite()

                    val startDate6 = arguments6[0] as String
                    val endDate6 = arguments6[1] as String
                    val specificReminder6 = arguments6[2] as String
                    val specificRepeat16 = arguments6[3] as String
                    val specificRepeat26 = arguments6[4] as String
                    val limit6 = arguments6[5] as Int

                    query = {
                        cbl_DAO.findDocInDateRangeReminderRepeatOrRepeat(
                            startDate6,
                            endDate6,
                            specificReminder6,
                            specificRepeat16,
                            specificRepeat26,
                            limit6
                        )
                    }
                }
            }

            // Q7: Find entries with null reminder and non-null repeat
            7 -> {
                prepare = {
                    val arguments7 =
                        cblViewModel.findEntriesReminderNullRepeatNotNullLimitOffsetBenchmarking_CouchbaseLite()

                    query = {
                        cbl_DAO.findDocumentsReminderNullRepeatNotNullLimitOffset(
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
                        cbl_DAO.countDocumentsByRepeatType()
                    }
                }
            }

            // Q9: Find earliest/latest event times in range with reminder
            9 -> {
                prepare = {
                    val arguments9 =
                        cblViewModel.findEarliestLatestEventTimesInRangeWithReminderBenchmarking_CouchbaseLite()

                    query = {
                        cbl_DAO.findEarliestDocumentsInRangeWithReminder(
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
                        cblViewModel.findEntriesContainsSpecificTextTimeIsLaterThanSpecifiedTimeBenchmarking_CouchbaseLite()

                    val textFragment10 = arguments10[0] as String
                    val timeFloor10 = arguments10[1] as Int

                    query = {
                        cbl_DAO.findDocTitleLikeTextTimeLater(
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

                cblViewModel.createFreshDatabase_CouchbaseLite()
                cbl_DAO = CBL_DAO()

                cblViewModel.insertDataSet_CouchbaseLite(i)

                prepare()

                iterPos = 0

                for (y in 1..(iterations + (l ?: 0))) {

                    if (l != null) {
                        if (y > l) {
                            benchmark(
                                "CouchbaseLite: query=$benchmarkType | datasetVariant=$i"
                            ) {
                                query()
                            }
                        } else {
                            query()
                        }
                    } else {
                        benchmark(
                            "CouchbaseLite: query=$benchmarkType | datasetVariant=$i"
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
                "CouchbaseLite_Query${benchmarkType}_${mode}_variant${i}_warmup${l ?: 0}_${System.currentTimeMillis()}.tsv"
            )

            pilotTimings.saveTsv(file)

            Log.d("BENCHMARK_FILE", "Saved: ${file.absolutePath}")
        }
    }

    suspend fun runBenchmarking_CBL() {

        // Q1: 10,000, 50,000 and 100,000 entries
        iteratorFunction(1, listOf(3, 4, 5))

        // Q3: 10,000, 50,000 and 100,000 entries
        iteratorFunction(3, listOf(3, 4, 5))

        // Q6: 10,000, 50,000 and 100,000 entries
        iteratorFunction(6, listOf(3, 4, 5))

        // Q7: 10,000, 50,000 and 100,000 entries
        iteratorFunction(7, listOf(3, 4, 5))

        // Q8: 100,000 entries
        iteratorFunction(8, listOf(5))

        // Q9: 10,000 and 100,000 entries
        iteratorFunction(9, listOf(3, 5))

        // Q10: 50,000 entries
        iteratorFunction(10, listOf(4))
    }
}
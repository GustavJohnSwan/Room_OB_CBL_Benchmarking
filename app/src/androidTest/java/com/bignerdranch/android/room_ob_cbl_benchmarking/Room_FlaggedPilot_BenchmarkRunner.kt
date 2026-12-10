package com.bignerdranch.android.room_ob_cbl_benchmarking

import android.app.Application
import android.util.Log
import com.bignerdranch.android.room_ob_cbl_benchmarking.buisness_logic.Room_ViewModel
import java.io.File

class Room_FlaggedPilot_BenchmarkRunner(
    private val application: Application
) {

    private val roomViewModel = Room_ViewModel(application)
    private var room_DAO = roomViewModel.room_DAO

    private var iterPos = 0
    private var repPos = 0
    private var timingCollector: TimingCollector? = null

    // Same timing helper as your existing runner.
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
                        roomViewModel.findEntriesInDateRangeBenchmarking_Room()

                    query = {
                        room_DAO.findEntriesInDateRange(
                            arguments2[0],
                            arguments2[1]
                        )
                    }
                }
            }

            // Q3: Find next entries
            3 -> {
                prepare = {
                    val arguments3 =
                        roomViewModel.findNextEntriesBenchmarking_Room()

                    val startDate = arguments3[0] as String
                    val endDate = arguments3[1] as String
                    val amount = arguments3[2] as Int

                    query = {
                        room_DAO.findNextEntries(
                            startDate,
                            endDate,
                            amount
                        )
                    }
                }
            }

            // Q4: Find entries with a specific reminder
            4 -> {
                prepare = {
                    val arguments5 =
                        roomViewModel.findEntriesWithSpecificReminderBenchmarking_Room()

                    query = {
                        room_DAO.findEntriesWithSpecificReminder(arguments5)
                    }
                }
            }

            // Q7: Find entries with null reminder and non-null repeat
            7 -> {
                prepare = {
                    val arguments7 =
                        roomViewModel.findEntriesReminderNullRepeatNotNullLimitOffsetBenchmarking_Room()

                    query = {
                        room_DAO.findEntriesReminderNullRepeatNotNullLimitOffset(
                            arguments7[0],
                            arguments7[1]
                        )
                    }
                }
            }

            // Q9: Find earliest/latest event times in range with reminder
            9 -> {
                prepare = {
                    val arguments9 =
                        roomViewModel.findEarliestLatestEventTimesInRangeWithReminderBenchmarking_Room()

                    query = {
                        room_DAO.findEarliestEventsInRangeWithReminder(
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
                        roomViewModel.findEntriesContainsSpecificTextTimeIsLaterThanSpecifiedTimeBenchmarking_Room()

                    val textFragment10 = arguments10[0] as String
                    val timeFloor10 = arguments10[1] as Int

                    query = {
                        room_DAO.findEntriesContainsSpecificTextTimeIsLaterThanSpecifiedTime(
                            textFragment10,
                            timeFloor10
                        )
                    }
                }
            }

            else -> error("Unknown benchmark type: $benchmarkType")
        }

        // Only run the dataset variants supplied by the caller.
        for (i in datasetVariants) {

            val l: Int? = null

            val iterations = 500
            val repetitions = 10

            val pilotTimings = TimingCollector(iterations, repetitions)
            timingCollector = pilotTimings
            repPos = 0

            for (x in 1..repetitions) {

                roomViewModel.createFreshDatabase_Room()
                room_DAO = roomViewModel.room_DAO

                // All selected queries use the full dataset.
                roomViewModel.insertDataSet_Room(i)

                prepare()

                iterPos = 0

                for (y in 1..(iterations + (l ?: 0))) {

                    if (l != null) {
                        if (y > l) {
                            benchmark(
                                "Room: query=$benchmarkType | datasetVariant=$i"
                            ) {
                                query()
                            }
                        } else {
                            query()
                        }
                    } else {
                        benchmark(
                            "Room: query=$benchmarkType | datasetVariant=$i"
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
                "Room_Query${benchmarkType}_${mode}_variant${i}_warmup${l ?: 0}_${System.currentTimeMillis()}.tsv"
            )

            pilotTimings.saveTsv(file)

            Log.d("BENCHMARK_FILE", "Saved: ${file.absolutePath}")
        }
    }

    suspend fun runBenchmarking_Room() {

        // Q2: 100 entries
        iteratorFunction(2, listOf(1))

        // Q3: 100 entries
        iteratorFunction(3, listOf(1))

        // Q4: 50,000 and 100,000 entries
        iteratorFunction(4, listOf(4, 5))

        // Q7: 100 entries
        iteratorFunction(7, listOf(1))

        // Q9: 100 entries
        iteratorFunction(9, listOf(1))

        // Q10: 100 entries
        iteratorFunction(10, listOf(1))
    }
}
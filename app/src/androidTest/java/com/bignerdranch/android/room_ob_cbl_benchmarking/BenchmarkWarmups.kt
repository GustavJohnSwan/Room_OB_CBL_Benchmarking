package com.bignerdranch.android.room_ob_cbl_benchmarking

object BenchmarkWarmups {

    // Map key represents query number: Q1, Q2, Q3, etc.
    // Dataset order: 100, 1,000, 10,000, 50,000, 100,000 entries.
    private val room = mapOf(
        1 to listOf(3, 3, 3, 3, 3),
        2 to listOf(3, 3, 11, 6, 36),
        3 to listOf(3, 3, 3, 3, 3),
        4 to listOf(3, 3, 5, 150, 70),
        5 to listOf(3, 6, 5, 6, 6),
        6 to listOf(5, 3, 6, 3, 4),
        7 to listOf(60, 6, 3, 3, 3),
        8 to listOf(3, 3, 3, 3, 3),
        9 to listOf(6, 6, 4, 4, 4),
        10 to listOf(3, 6, 4, 6, 5)
    )

    private val ob = mapOf(
        1 to listOf(3, 6, 6, 6, 11),
        2 to listOf(11, 6, 35, 15, 25),
        3 to listOf(3, 6, 8, 8, 11),
        4 to listOf(3, 4, 7, 11, 30),
        5 to listOf(6, 4, 30, 8, 5),
        6 to listOf(5, 20, 11, 7, 8),
        7 to listOf(6, 200, 6, 7, 7),
        8 to listOf(4, 6, 6, 4, 4),
        9 to listOf(4, 5, 5, 5, 6),
        10 to listOf(5, 5, 5, 6, 8)
    )

    private val cbl = mapOf(
        1 to listOf(5, 6, 150, 15, 70),
        2 to listOf(5, 20, 12, 9, 8),
        3 to listOf(3, 100, 100, 6, 4),
        4 to listOf(4, 90, 55, 28, 26),
        5 to listOf(5, 50, 16, 12, 12),
        6 to listOf(6, 230, 6, 4, 6),
        7 to listOf(6, 10, 180, 11, 4),
        8 to listOf(11, 4, 6, 5, 5),
        9 to listOf(4, 4, 9, 5, 6),
        10 to listOf(4, 6, 6, 125, 50)
    )




    fun getWarmup(dataBase: Int, query: Int, dataSet: Int): Int {

        require(dataSet in 1..5) {
            "Unknown dataset variant: $dataSet"
        }

        val warmupMap: Map<Int, List<Int>>

        when(dataBase) {
            1 -> warmupMap = room
            2 -> warmupMap = ob
            3 -> warmupMap = cbl
            else -> error("Unknown database: $dataBase")
        }

        val warmupList = warmupMap[query]?: error("No warmup configured for database $dataBase, query $query")
        val warmupValue = warmupList[dataSet - 1]

        return warmupValue
    }
}
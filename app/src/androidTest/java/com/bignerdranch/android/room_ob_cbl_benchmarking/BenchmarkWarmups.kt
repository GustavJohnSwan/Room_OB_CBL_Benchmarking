package com.bignerdranch.android.room_ob_cbl_benchmarking

object BenchmarkWarmups {

    // map key represents query number - Q1, Q2, Q3 ect.
    // the map second element is a list of warmup periods for each corresponding data set size in sequence
    private val room = mapOf(
        1 to listOf(3, 3, 3, 3, 3),
        2 to listOf(3, 3, 3, 3, 21),
        3 to listOf(5, 5, 5, 5, 5),
        4 to listOf(5, 5, 5, 180, 70),
        5 to listOf(3, 4, 5, 6, 6),
        6 to listOf(5, 5, 5, 5, 5),
        7 to listOf(4, 3, 3, 3, 3),
        8 to listOf(3, 3, 3, 3, 3),
        9 to listOf(4, 3, 3, 3, 3),
        10 to listOf(4, 3, 3, 3, 3)
    )

    private val ob = mapOf(
        1 to listOf(3, 3, 3, 3, 6),
        2 to listOf(6, 6, 11, 8, 11),
        3 to listOf(3, 3, 6, 3, 6),
        4 to listOf(11, 3, 3, 12, 26),
        5 to listOf(4, 4, 8, 8, 11),
        6 to listOf(3, 6, 3, 3, 6),
        7 to listOf(5, 6, 3, 5, 6),
        8 to listOf(4, 7, 4, 4, 4),
        9 to listOf(4, 11, 9, 4, 4),
        10 to listOf(4, 6, 11, 6, 6)
    )

    private val cbl = mapOf(
        1 to listOf(4, 4, 4, 4, 3),
        2 to listOf(51, 21, 11, 9, 7),
        3 to listOf(6, 6, 11, 5, 6),
        4 to listOf(6, 71, 62, 29, 26),
        5 to listOf(15, 30, 21, 12, 10),
        6 to listOf(6, 15, 11, 8, 6),
        7 to listOf(6, 6, 6, 5, 5),
        8 to listOf(5, 5, 6, 5, 6),
        9 to listOf(4, 51, 5, 5, 4),
        10 to listOf(5, 4, 6, 4, 5)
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
package com.notebook.trader.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.notebook.trader.data.AppDatabase
import com.notebook.trader.data.ProductType
import com.notebook.trader.data.TradeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.Charset
import java.text.DecimalFormat

class TradeViewModel(private val appContext: Context) : ViewModel() {
    private val dao = AppDatabase.get(appContext).tradeDao()

    val uiState: StateFlow<UiState> = dao.observeAll()
        .map { items ->
            val totalNetProfit = items.sumOf { it.netProfit }
            val totalRebate = items.sumOf { it.rebate }
            val totalFee = items.sumOf { it.fee }
            UiState(
                items = items,
                totalNetProfit = totalNetProfit,
                totalRebate = totalRebate,
                totalFee = totalFee
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    fun upsert(item: TradeItem) {
        viewModelScope.launch(Dispatchers.IO) { dao.upsert(item) }
    }

    fun delete(item: TradeItem) {
        viewModelScope.launch(Dispatchers.IO) { dao.delete(item) }
    }

    fun clearAll() {
        viewModelScope.launch(Dispatchers.IO) { dao.clear() }
    }

    fun exportToCsv(targetUri: Uri, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = appContext.contentResolver
                resolver.openOutputStream(targetUri)?.use { os ->
                    OutputStreamWriter(os, Charsets.UTF_8).use { writer ->
                        writer.write("型号,产品类型,成本,实际成交价,进货运费,发货运费,总运费,手续费,当面交易免手续费,是否退货,转回高,到手利润,是否售出,成交月份,标价,CPU,显卡,内存+储存\n")
                        val df = DecimalFormat("0.##")
                        uiState.value.items.forEach { i ->
                            writer.write(
                                listOf(
                                    escapeCsv(i.modelName),
                                    i.productType.name,
                                    df.format(i.cost),
                                    df.format(i.salePrice),
                                    df.format(i.inboundShipping),
                                    df.format(i.outboundShipping),
                                    df.format(i.totalShipping),
                                    df.format(i.fee),
                                    if (i.feeWaived) "是" else "否",
                                    if (i.hasReturn) "是" else "否",
                                    df.format(i.rebate),
                                    df.format(i.netProfit),
                                    if (i.sold) "是" else "否",
                                    i.dealMonth,
                                    i.listPrice?.let { df.format(it) } ?: "",
                                    escapeCsv(i.cpu ?: ""),
                                    escapeCsv(i.gpu ?: ""),
                                    escapeCsv(i.memoryStorage ?: "")
                                ).joinToString(",") + "\n"
                            )
                        }
                    }
                }
                onDone(true)
            } catch (_: Exception) {
                onDone(false)
            }
        }
    }

    fun importFromCsv(sourceUri: Uri, onDone: (Boolean, Int) -> Unit = { _, _ -> }) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = appContext.contentResolver
                val charset: Charset = Charsets.UTF_8
                val items = mutableListOf<TradeItem>()
                resolver.openInputStream(sourceUri)?.use { input ->
                    BufferedReader(InputStreamReader(input, charset)).use { br ->
                        val header = br.readLine() ?: ""
                        val columns = header.split(',').map { it.trim() }
                        val hasHeader = columns.any { it.contains("型号") || it.contains("产品类型") }
                        val index = if (hasHeader) headerIndex(columns) else emptyMap()
                        var line: String?
                        while (true) {
                            line = br.readLine()
                            if (line == null) break
                            if (line.isBlank()) continue
                            val row = parseCsvLine(line)
                            val item = if (hasHeader) fromRowWithHeader(row, index) else fromRowByPosition(row)
                            if (item != null) items.add(item)
                        }
                    }
                }
                items.forEach { dao.upsert(it) }
                onDone(true, items.size)
            } catch (_: Exception) {
                onDone(false, 0)
            }
        }
    }

    private fun headerIndex(columns: List<String>): Map<String, Int> = buildMap {
        columns.forEachIndexed { idx, name ->
            put(name, idx)
        }
    }

    private fun fromRowWithHeader(row: List<String>, idx: Map<String, Int>): TradeItem? {
        fun col(vararg names: String): String? {
            for (n in names) {
                val v = idx[n]?.let { i -> row.getOrNull(i) }?.trim()
                if (!v.isNullOrEmpty()) return v
            }
            return null
        }
        val modelName = col("型号", "型号（红色记录代表有退货）") ?: return null
        val productType = parseProductType(col("产品类型")) ?: inferTypeByModel(modelName)
        val cost = parseFlexibleNumber(col("成本")) ?: 0.0
        val sale = parseFlexibleNumber(col("实际成交价")) ?: 0.0
        val totalShippingCsv = parseFlexibleNumber(col("总运费"))
        val inShip = parseFlexibleNumber(col("进货运费")) ?: 0.0
        val outShip = parseFlexibleNumber(col("发货运费")) ?: 0.0
        val inbound = if (totalShippingCsv != null && inShip == 0.0 && outShip == 0.0) totalShippingCsv else inShip
        val outbound = if (totalShippingCsv != null && inShip == 0.0 && outShip == 0.0) 0.0 else outShip
        val feeWaived = parseBoolean(col("当面交易免手续费", "当面交易", "免手续费")) ?: false
        val hasReturn = parseBoolean(col("是否退货", "退货")) ?: false
        val sold = parseBoolean(col("是否售出")) ?: true
        val month = col("成交月份") ?: ""
        val listPrice = parseFlexibleNumber(col("标价"))
        val cpu = col("cpu", "CPU")
        val gpu = col("显卡")
        val ms = col("内存+储存")
        return TradeItem(
            modelName = modelName,
            productType = productType,
            cost = cost,
            salePrice = sale,
            inboundShipping = inbound,
            outboundShipping = outbound,
            feeWaived = feeWaived,
            hasReturn = hasReturn,
            sold = sold,
            dealMonth = month,
            listPrice = listPrice,
            cpu = cpu,
            gpu = gpu,
            memoryStorage = ms
        )
    }

    private fun fromRowByPosition(row: List<String>): TradeItem? {
        val model = row.getOrNull(0)?.trim()?.ifBlank { null } ?: return null
        val type = parseProductType(row.getOrNull(1)) ?: inferTypeByModel(model)
        val cost = parseFlexibleNumber(row.getOrNull(2)) ?: 0.0
        val sale = parseFlexibleNumber(row.getOrNull(3)) ?: 0.0
        val totalShip = parseFlexibleNumber(row.getOrNull(4))
        val inShip = parseFlexibleNumber(row.getOrNull(7)) ?: 0.0
        val outShip = parseFlexibleNumber(row.getOrNull(8)) ?: 0.0
        val inbound = if (totalShip != null && inShip == 0.0 && outShip == 0.0) totalShip else inShip
        val outbound = if (totalShip != null && inShip == 0.0 && outShip == 0.0) 0.0 else outShip
        val sold = parseBoolean(row.getOrNull(9)) ?: true
        val month = row.getOrNull(10)?.trim() ?: ""
        val listPrice = parseFlexibleNumber(row.getOrNull(11))
        val cpu = row.getOrNull(12)?.trim()?.ifBlank { null }
        val gpu = row.getOrNull(13)?.trim()?.ifBlank { null }
        val ms = row.getOrNull(14)?.trim()?.ifBlank { null }
        return TradeItem(
            modelName = model,
            productType = type,
            cost = cost,
            salePrice = sale,
            inboundShipping = inbound,
            outboundShipping = outbound,
            feeWaived = false,
            hasReturn = false,
            sold = sold,
            dealMonth = month,
            listPrice = listPrice,
            cpu = cpu,
            gpu = gpu,
            memoryStorage = ms
        )
    }

    private fun parseProductType(text: String?): ProductType? {
        val t = text?.trim()?.lowercase() ?: return null
        return when {
            t.contains("笔记本") || t.contains("laptop") -> ProductType.Laptop
            t.contains("手机") || t.contains("phone") || t.contains("iphone") -> ProductType.Phone
            t.contains("游戏机") || t.contains("switch") || t.contains("ps4") || t.contains("ps5") || t.contains("console") -> ProductType.GameConsole
            t.contains("相机") || t.contains("camera") || t.contains("尼康") || t.contains("佳能") -> ProductType.Camera
            else -> runCatching { ProductType.valueOf(t.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }) }.getOrNull()
        }
    }

    private fun inferTypeByModel(model: String): ProductType {
        val m = model.lowercase()
        return when {
            listOf("iphone", "rog7", "一加", "oppo", "redmi", "红魔", "华为", "pura").any { m.contains(it) } -> ProductType.Phone
            listOf("switch", "ps4", "ps5", "xbox", "retroid", "游戏机").any { m.contains(it) } -> ProductType.GameConsole
            listOf("相机", "nikon", "canon", "尼康", "佳能").any { m.contains(it) } -> ProductType.Camera
            else -> ProductType.Laptop
        }
    }

    private fun parseBoolean(text: String?): Boolean? {
        val v = text?.trim()?.lowercase() ?: return null
        return when (v) {
            "是", "已售", "true", "1", "y", "yes" -> true
            "否", "未售", "false", "0", "n", "no" -> false
            else -> null
        }
    }

    private fun parseFlexibleNumber(text: String?): Double? {
        if (text == null) return null
        val cleaned = text.trim()
            .replace("（退货）", "")
            .replace("（已售出）", "")
            .replace("（游戏机）", "")
            .replace("（手机）", "")
            .replace("（相机）", "")
            .replace("（", "(")
            .replace("）", ")")
            .replace(" ", "")
        val plusSplit = cleaned.split('+')
        if (plusSplit.size > 1) {
            return plusSplit.sumOf { segment -> segment.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0 }
        }
        val tokens = cleaned.split(' ').filter { it.isNotBlank() }
        if (tokens.size > 1) {
            val lastNum = tokens.last().filter { it.isDigit() || it == '.' }.toDoubleOrNull()
            if (lastNum != null) return lastNum
        }
        return cleaned.replace(",", "").filter { it.isDigit() || it == '.' }.toDoubleOrNull()
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when (c) {
                '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"'); i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ',' -> {
                    if (inQuotes) sb.append(c) else { result.add(sb.toString()); sb.clear() }
                }
                else -> sb.append(c)
            }
            i++
        }
        result.add(sb.toString())
        return result
    }

    private fun escapeCsv(s: String): String {
        return if (s.contains(',') || s.contains('"') || s.contains('\n')) {
            '"' + s.replace("\"", "\"\"") + '"'
        } else s
    }

    data class UiState(
        val items: List<TradeItem> = emptyList(),
        val totalNetProfit: Double = 0.0,
        val totalRebate: Double = 0.0,
        val totalFee: Double = 0.0
    )

    companion object {
        fun factory(appContext: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return TradeViewModel(appContext.applicationContext) as T
                }
            }
    }
}

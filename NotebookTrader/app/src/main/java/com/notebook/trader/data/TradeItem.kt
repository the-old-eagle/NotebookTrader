package com.notebook.trader.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trade_items")
data class TradeItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelName: String, // 型号
    val productType: ProductType, // 产品类型
    val cost: Double, // 成本
    val salePrice: Double, // 实际成交价
    val inboundShipping: Double, // 进货运费
    val outboundShipping: Double, // 发货运费
    val feeWaived: Boolean = false, // 当面交易免手续费
    val hasReturn: Boolean = false, // 是否退货（仅标记）
    val sold: Boolean, // 是否售出
    val dealMonth: String, // 成交月份（原样存储，例如 5月、2025-08）
    val listPrice: Double?, // 标价（可空）
    val cpu: String?,
    val gpu: String?,
    val memoryStorage: String? // 内存+储存
) {
    val totalShipping: Double get() = inboundShipping + outboundShipping
    val fee: Double get() = if (feeWaived) 0.0 else salePrice * 0.006
    val netProfit: Double get() = (salePrice - cost - totalShipping - fee) * 0.3
    val rebate: Double get() = salePrice - fee - netProfit // 转回高
}

enum class ProductType {
    Laptop, Phone, GameConsole, Camera
}

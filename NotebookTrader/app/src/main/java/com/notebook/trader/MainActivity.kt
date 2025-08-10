package com.notebook.trader

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.notebook.trader.data.ProductType
import com.notebook.trader.data.TradeItem
import com.notebook.trader.ui.TradeViewModel

class MainActivity : ComponentActivity() {
    private val tradeViewModel: TradeViewModel by viewModels { TradeViewModel.factory(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            App(tradeViewModel)
        }
    }
}

@Composable
fun App(vm: TradeViewModel) {
    val navController = rememberNavController()
    var editingItem by remember { mutableStateOf<TradeItem?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("NotebookTrader") }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentRoute(navController) == "form",
                    onClick = { navController.navigate("form") },
                    label = { Text("录入") },
                    icon = {}
                )
                NavigationBarItem(
                    selected = currentRoute(navController) == "list",
                    onClick = { navController.navigate("list") },
                    label = { Text("清单") },
                    icon = {}
                )
                NavigationBarItem(
                    selected = currentRoute(navController) == "report",
                    onClick = { navController.navigate("report") },
                    label = { Text("报表") },
                    icon = {}
                )
            }
        }
    ) { inner ->
        NavHost(
            navController = navController,
            startDestination = "form",
            modifier = Modifier.padding(inner)
        ) {
            composable("form") { TradeFormScreen(vm, editingItem) { editingItem = null } }
            composable("list") { TradeListScreen(vm, onEdit = { item -> editingItem = item; navController.navigate("form") }) }
            composable("report") { ReportScreen(vm) }
        }
    }
}

@Composable
fun TradeFormScreen(vm: TradeViewModel, editing: TradeItem?, onDoneEdit: () -> Unit) {
    var modelName by remember(editing) { mutableStateOf(editing?.modelName ?: "") }
    var productType by remember(editing) { mutableStateOf(editing?.productType ?: ProductType.Laptop) }
    var cost by remember(editing) { mutableStateOf(editing?.cost?.toString() ?: "") }
    var salePrice by remember(editing) { mutableStateOf(editing?.salePrice?.toString() ?: "") }
    var inboundShipping by remember(editing) { mutableStateOf(editing?.inboundShipping?.toString() ?: "") }
    var outboundShipping by remember(editing) { mutableStateOf(editing?.outboundShipping?.toString() ?: "") }
    var feeWaived by remember(editing) { mutableStateOf(editing?.feeWaived ?: false) }
    var hasReturn by remember(editing) { mutableStateOf(editing?.hasReturn ?: false) }
    var sold by remember(editing) { mutableStateOf(editing?.sold ?: true) }
    var dealMonth by remember(editing) { mutableStateOf(editing?.dealMonth ?: "2025-08") }
    var listPrice by remember(editing) { mutableStateOf(editing?.listPrice?.toString() ?: "") }
    var cpu by remember(editing) { mutableStateOf(editing?.cpu ?: "") }
    var gpu by remember(editing) { mutableStateOf(editing?.gpu ?: "") }
    var memoryStorage by remember(editing) { mutableStateOf(editing?.memoryStorage ?: "") }

    val costNum = cost.toDoubleOrNull() ?: 0.0
    val saleNum = salePrice.toDoubleOrNull() ?: 0.0
    val inShip = inboundShipping.toDoubleOrNull() ?: 0.0
    val outShip = outboundShipping.toDoubleOrNull() ?: 0.0
    val totalShipping = inShip + outShip
    val fee = if (feeWaived) 0.0 else saleNum * 0.006
    val netProfit = (saleNum - costNum - totalShipping - fee) * 0.3
    val rebate = saleNum - fee - netProfit

    Column(Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = modelName, onValueChange = { modelName = it }, label = { Text("型号") })
        ProductTypeSelector(productType) { productType = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(cost, { cost = it }, "成本")
            NumberField(salePrice, { salePrice = it }, "实际成交价")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(inboundShipping, { inboundShipping = it }, "进货运费")
            NumberField(outboundShipping, { outboundShipping = it }, "发货运费")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("当面交易免手续费：")
            AssistChip(onClick = { feeWaived = !feeWaived }, label = { Text(if (feeWaived) "是" else "否") })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("是否退货：")
            AssistChip(onClick = { hasReturn = !hasReturn }, label = { Text(if (hasReturn) "是" else "否") })
        }
        OutlinedTextField(value = dealMonth, onValueChange = { dealMonth = it }, label = { Text("成交月份 (可填 5月 或 2025-08)") })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(listPrice, { listPrice = it }, "标价")
            OutlinedTextField(value = cpu, onValueChange = { cpu = it }, label = { Text("CPU") }, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = gpu, onValueChange = { gpu = it }, label = { Text("显卡") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = memoryStorage, onValueChange = { memoryStorage = it }, label = { Text("内存+储存") }, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("是否售出：")
            AssistChip(onClick = { sold = !sold }, label = { Text(if (sold) "已售" else "未售") })
        }
        Divider()
        Text("总运费：$totalShipping  手续费：$fee")
        Text("到手利润：$netProfit  转回高：$rebate")
        Button(onClick = {
            val newItem = TradeItem(
                id = editing?.id ?: 0,
                modelName = modelName,
                productType = productType,
                cost = costNum,
                salePrice = saleNum,
                inboundShipping = inShip,
                outboundShipping = outShip,
                feeWaived = feeWaived,
                hasReturn = hasReturn,
                sold = sold,
                dealMonth = dealMonth,
                listPrice = listPrice.toDoubleOrNull(),
                cpu = cpu.ifBlank { null },
                gpu = gpu.ifBlank { null },
                memoryStorage = memoryStorage.ifBlank { null }
            )
            vm.upsert(newItem)
            if (editing != null) onDoneEdit()
            if (editing == null) {
                modelName = ""; cost = ""; salePrice = ""; inboundShipping = ""; outboundShipping = ""; listPrice = ""; cpu = ""; gpu = ""; memoryStorage = ""; feeWaived = false; hasReturn = false
            }
        }) { Text(if (editing != null) "保存修改" else "保存/更新") }
    }
}

@Composable
fun NumberField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.weight(1f)) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
fun ProductTypeSelector(selected: ProductType, onSelected: (ProductType) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProductType.values().forEach { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelected(type) },
                label = { Text(typeLabel(type)) }
            )
        }
    }
}

private fun typeLabel(t: ProductType): String = when (t) {
    ProductType.Laptop -> "笔记本"
    ProductType.Phone -> "手机"
    ProductType.GameConsole -> "游戏机"
    ProductType.Camera -> "相机"
}

@Composable
fun TradeListScreen(vm: TradeViewModel, onEdit: (TradeItem) -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) vm.exportToCsv(uri) {}
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.importFromCsv(uri) { _, _ -> }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { importLauncher.launch(arrayOf("text/*", "application/csv")) }) { Text("导入CSV") }
            Button(onClick = { exportLauncher.launch("交易明细.csv") }) { Text("导出CSV") }
            Button(onClick = { vm.clearAll() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("清空数据") }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.items) { item ->
                ElevatedCard(Modifier.fillMaxWidth().clickable { onEdit(item) }) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("型号：${item.modelName}  (${typeLabel(item.productType)})")
                        Text("成交价：${item.salePrice}  成本：${item.cost}  月份：${item.dealMonth}")
                        Text("总运费：${item.totalShipping}  手续费：${item.fee}  免手续费：${if (item.feeWaived) "是" else "否"}  退货：${if (item.hasReturn) "是" else "否"}")
                        Text("到手利润：${item.netProfit}  转回高：${item.rebate}")
                    }
                }
            }
        }
    }
}

@Composable
fun ReportScreen(vm: TradeViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val byType = remember(state.items) {
        state.items.groupBy { it.productType }.mapValues { (_, list) ->
            ReportRow(
                count = list.size,
                revenue = list.sumOf { it.salePrice },
                cost = list.sumOf { it.cost },
                profit = list.sumOf { it.netProfit }
            )
        }
    }
    val totals = ReportRow(
        count = state.items.size,
        revenue = state.items.sumOf { it.salePrice },
        cost = state.items.sumOf { it.cost },
        profit = state.items.sumOf { it.netProfit }
    )

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("汇总", style = MaterialTheme.typography.titleMedium) }
        item { Text("单数：${totals.count}  营收：${totals.revenue}  成本：${totals.cost}  到手利润：${totals.profit}") }
        item { Divider() }
        items(byType.entries.toList()) { (type, row) ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(typeLabel(type), style = MaterialTheme.typography.titleSmall)
                    Text("单数：${row.count}")
                    Text("营收：${row.revenue}  成本：${row.cost}")
                    Text("到手利润：${row.profit}")
                }
            }
        }
    }
}

data class ReportRow(
    val count: Int,
    val revenue: Double,
    val cost: Double,
    val profit: Double
)

@Composable
private fun currentRoute(navController: NavHostController): String? {
    val entry by navController.currentBackStackEntryAsState()
    return entry?.destination?.route
}

<template>
  <scroll-view scroll-y class="page">
    <view class="toolbar">
      <button size="mini" @click="importFromDownloads">
        从下载目录导入 Sheet1.csv
      </button>
      <button size="mini" type="primary" @click="exportCsv">
        导出CSV到下载目录
      </button>
      <button size="mini" type="warn" @click="clearAll">清空数据</button>
    </view>
    <view class="toolbar">
      <textarea
        v-model="csvText"
        placeholder="或在此粘贴CSV文本，然后点下方导入"
        style="
          width: 100%;
          min-height: 200rpx;
          background: #fff;
          border-radius: 8rpx;
          padding: 12rpx;
        "
      />
      <button size="mini" @click="importFromText">从文本导入</button>
    </view>

    <view v-for="item in items" :key="item.id" class="card">
      <view class="row title"
        >{{ item.modelName }}（{{ typeLabel(item.productType) }}）</view
      >
      <view class="row"
        >成交价：{{ item.salePrice }} 成本：{{ item.cost }} 月份：{{
          item.dealMonth
        }}</view
      >
      <view class="row"
        >总运费：{{ totalShipping(item).toFixed(2) }} 手续费：{{
          fee(item).toFixed(2)
        }}
        免手续费：{{ item.feeWaived ? "是" : "否" }}</view
      >
      <view class="row"
        >到手利润：{{ netProfit(item).toFixed(2) }} 转回高：{{
          rebate(item).toFixed(2)
        }}</view
      >
    </view>
  </scroll-view>
</template>
<script setup>
import { ref } from "vue";
import {
  items,
  clear,
  exportToCsv,
  importCsvText,
  ProductType,
  importFromDownloadsSheet,
} from "../../store/db.js";

const csvText = ref("");

function clearAll() {
  uni.showModal({
    title: "确认",
    content: "清空所有数据？",
    success(res) {
      if (res.confirm) {
        clear();
        uni.showToast({ title: "已清空" });
      }
    },
  });
}

function exportCsv() {
  exportToCsv();
}

function importFromText() {
  const count = importCsvText(csvText.value);
  uni.showToast({ title: `导入${count}条` });
}

function importFromDownloads() {
  importFromDownloadsSheet((ok, count) => {
    if (ok) uni.showToast({ title: `导入${count}条` });
    else uni.showToast({ title: "导入失败", icon: "error" });
  });
}

function totalShipping(i) {
  return Number(i.inboundShipping || 0) + Number(i.outboundShipping || 0);
}
function fee(i) {
  return i.feeWaived ? 0 : Number(i.salePrice || 0) * 0.006;
}
function netProfit(i) {
  return (
    (Number(i.salePrice || 0) -
      Number(i.cost || 0) -
      totalShipping(i) -
      fee(i)) *
    0.3
  );
}
function rebate(i) {
  return Number(i.salePrice || 0) - fee(i) - netProfit(i);
}

function typeLabel(t) {
  return t === ProductType.Phone
    ? "手机"
    : t === ProductType.GameConsole
    ? "游戏机"
    : t === ProductType.Camera
    ? "相机"
    : "笔记本";
}
</script>
<style scoped>
.page {
  padding: 12rpx;
}
.toolbar {
  display: flex;
  gap: 12rpx;
  align-items: center;
  padding: 8rpx 0;
  flex-wrap: wrap;
}
.card {
  background: #fff;
  border-radius: 12rpx;
  padding: 20rpx;
  margin: 12rpx 0;
}
.row {
  margin: 6rpx 0;
  color: #333;
}
.title {
  font-weight: 600;
}
</style>

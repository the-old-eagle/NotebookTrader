<template>
  <scroll-view scroll-y class="page">
    <view class="card">
      <view class="title">汇总</view>
      <view
        >单数：{{ total.count }} 营收：{{ total.revenue.toFixed(2) }} 成本：{{
          total.cost.toFixed(2)
        }}
        到手利润：{{ total.profit.toFixed(2) }}</view
      >
    </view>

    <view v-for="row in byType" :key="row.type" class="card">
      <view class="title">{{ row.label }}</view>
      <view>单数：{{ row.count }}</view>
      <view
        >营收：{{ row.revenue.toFixed(2) }} 成本：{{
          row.cost.toFixed(2)
        }}</view
      >
      <view>到手利润：{{ row.profit.toFixed(2) }}</view>
    </view>
  </scroll-view>
</template>
<script setup>
import { computed } from "vue";
import { items, ProductType } from "../../store/db.js";

const total = computed(() => {
  const it = items.value;
  return {
    count: it.length,
    revenue: it.reduce((s, a) => s + Number(a.salePrice || 0), 0),
    cost: it.reduce((s, a) => s + Number(a.cost || 0), 0),
    profit: it.reduce(
      (s, a) =>
        s +
        (Number(a.salePrice || 0) -
          Number(a.cost || 0) -
          (Number(a.inboundShipping || 0) + Number(a.outboundShipping || 0)) -
          (a.feeWaived ? 0 : Number(a.salePrice || 0) * 0.006)) *
          0.3,
      0
    ),
  };
});

const byType = computed(() => {
  const map = new Map();
  items.value.forEach((a) => {
    const key = a.productType ?? ProductType.Laptop;
    const group = map.get(key) || {
      type: key,
      count: 0,
      revenue: 0,
      cost: 0,
      profit: 0,
    };
    group.count++;
    group.revenue += Number(a.salePrice || 0);
    group.cost += Number(a.cost || 0);
    group.profit +=
      (Number(a.salePrice || 0) -
        Number(a.cost || 0) -
        (Number(a.inboundShipping || 0) + Number(a.outboundShipping || 0)) -
        (a.feeWaived ? 0 : Number(a.salePrice || 0) * 0.006)) *
      0.3;
    map.set(key, group);
  });
  return Array.from(map.values()).map((g) => ({
    ...g,
    label:
      g.type === ProductType.Phone
        ? "手机"
        : g.type === ProductType.GameConsole
        ? "游戏机"
        : g.type === ProductType.Camera
        ? "相机"
        : "笔记本",
  }));
});
</script>
<style scoped>
.page {
  padding: 12rpx;
}
.card {
  background: #fff;
  border-radius: 12rpx;
  padding: 20rpx;
  margin: 12rpx 0;
}
.title {
  font-weight: 600;
  margin-bottom: 8rpx;
}
</style>

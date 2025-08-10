<template>
  <scroll-view scroll-y class="page">
    <view class="card">
      <view class="row"
        ><text class="label">型号</text
        ><input class="ipt" v-model="modelName" placeholder="如：小新Pro16"
      /></view>
      <view class="row">
        <text class="label">产品类型</text>
        <picker
          :range="typeOptions"
          :value="typeIndex"
          @change="(e) => (typeIndex = e.detail.value)"
        >
          <view class="picker">{{ typeOptions[typeIndex] }}</view>
        </picker>
      </view>
      <view class="row"
        ><text class="label">成本</text
        ><input class="ipt" v-model.number="cost" type="digit" placeholder="0"
      /></view>
      <view class="row"
        ><text class="label">实际成交价</text
        ><input
          class="ipt"
          v-model.number="salePrice"
          type="digit"
          placeholder="0"
      /></view>
      <view class="row"
        ><text class="label">进货运费</text
        ><input
          class="ipt"
          v-model.number="inboundShipping"
          type="digit"
          placeholder="0"
      /></view>
      <view class="row"
        ><text class="label">发货运费</text
        ><input
          class="ipt"
          v-model.number="outboundShipping"
          type="digit"
          placeholder="0"
      /></view>
      <view class="row">
        <text class="label">当面交易免手续费</text>
        <switch
          :checked="feeWaived"
          @change="(e) => (feeWaived = e.detail.value)"
        />
      </view>
      <view class="row">
        <text class="label">是否售出</text>
        <switch :checked="sold" @change="(e) => (sold = e.detail.value)" />
      </view>
      <view class="row"
        ><text class="label">成交月份</text
        ><input class="ipt" v-model="dealMonth" placeholder="如 5月 或 2025-08"
      /></view>
      <view class="row"
        ><text class="label">标价</text
        ><input
          class="ipt"
          v-model.number="listPrice"
          type="digit"
          placeholder="可空"
      /></view>
      <view class="row"
        ><text class="label">CPU</text
        ><input class="ipt" v-model="cpu" placeholder="可空"
      /></view>
      <view class="row"
        ><text class="label">显卡</text
        ><input class="ipt" v-model="gpu" placeholder="可空"
      /></view>
      <view class="row"
        ><text class="label">内存+储存</text
        ><input class="ipt" v-model="memoryStorage" placeholder="可空"
      /></view>
    </view>

    <view class="card">
      <view class="calc">总运费：{{ totalShipping.toFixed(2) }}</view>
      <view class="calc">手续费：{{ fee.toFixed(2) }}</view>
      <view class="calc">到手利润：{{ netProfit.toFixed(2) }}</view>
      <view class="calc">转回高：{{ rebate.toFixed(2) }}</view>
    </view>

    <view class="btns">
      <button type="primary" @click="save">保存/更新</button>
      <button @click="reset">重置</button>
    </view>
  </scroll-view>
</template>
<script setup>
import { ref, computed } from "vue";
import { ProductType, saveItem } from "../../store/db.js";

const modelName = ref("");
const typeOptions = ["笔记本", "手机", "游戏机", "相机"];
const typeIndex = ref(0);
const cost = ref(0);
const salePrice = ref(0);
const inboundShipping = ref(0);
const outboundShipping = ref(0);
const feeWaived = ref(false);
const sold = ref(true);
const dealMonth = ref("");
const listPrice = ref();
const cpu = ref("");
const gpu = ref("");
const memoryStorage = ref("");

const totalShipping = computed(
  () => Number(inboundShipping.value || 0) + Number(outboundShipping.value || 0)
);
const fee = computed(() =>
  feeWaived.value ? 0 : Number(salePrice.value || 0) * 0.006
);
const netProfit = computed(
  () =>
    (Number(salePrice.value || 0) -
      Number(cost.value || 0) -
      totalShipping.value -
      fee.value) *
    0.3
);
const rebate = computed(
  () => Number(salePrice.value || 0) - fee.value - netProfit.value
);

function save() {
  const item = {
    id: Date.now(),
    modelName: modelName.value.trim(),
    productType: [
      ProductType.Laptop,
      ProductType.Phone,
      ProductType.GameConsole,
      ProductType.Camera,
    ][typeIndex.value],
    cost: Number(cost.value || 0),
    salePrice: Number(salePrice.value || 0),
    inboundShipping: Number(inboundShipping.value || 0),
    outboundShipping: Number(outboundShipping.value || 0),
    feeWaived: feeWaived.value,
    sold: sold.value,
    dealMonth: dealMonth.value.trim(),
    listPrice:
      listPrice.value == null || listPrice.value === ""
        ? null
        : Number(listPrice.value),
    cpu: cpu.value.trim() || "",
    gpu: gpu.value.trim() || "",
    memoryStorage: memoryStorage.value.trim() || "",
  };
  saveItem(item);
  uni.showToast({ title: "已保存" });
}
function reset() {
  modelName.value = "";
  typeIndex.value = 0;
  cost.value = 0;
  salePrice.value = 0;
  inboundShipping.value = 0;
  outboundShipping.value = 0;
  feeWaived.value = false;
  sold.value = true;
  dealMonth.value = "";
  listPrice.value = null;
  cpu.value = "";
  gpu.value = "";
  memoryStorage.value = "";
}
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
.row {
  display: flex;
  align-items: center;
  margin: 10rpx 0;
}
.label {
  width: 220rpx;
  color: #333;
}
.ipt {
  flex: 1;
  background: #f1f2f4;
  padding: 10rpx 16rpx;
  border-radius: 8rpx;
}
.picker {
  flex: 1;
  background: #f1f2f4;
  padding: 10rpx 16rpx;
  border-radius: 8rpx;
}
.calc {
  margin: 6rpx 0;
  color: #666;
}
.btns {
  display: flex;
  gap: 20rpx;
  padding: 12rpx;
}
</style>

<template>
  <footer class="site-footer">
    <div class="container footer-grid">
      <div class="footer-brand">
        <div class="footer-brand-row">
          <AppLogo :size="30" />
          <span class="footer-brand-title">科研设备共享平台</span>
        </div>
        <p class="footer-desc">
          面向高校科研协作的课程演示门户，集中展示北辰校区与红桥校区实验仪器开放资源，提供在线预约、单位审批与使用评价全流程管理。
        </p>
      </div>

      <div class="footer-col">
        <h4>平台导航</h4>
        <ul>
          <li><RouterLink to="/">门户首页</RouterLink></li>
          <li><RouterLink to="/instruments">仪器预约</RouterLink></li>
          <li><RouterLink to="/news">通知公告</RouterLink></li>
          <li><RouterLink to="/guide">使用指南</RouterLink></li>
        </ul>
      </div>

      <div class="footer-col">
        <h4>开放分类</h4>
        <ul>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '显微成像' } }">显微成像</RouterLink></li>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '光谱分析' } }">光谱分析</RouterLink></li>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '色谱质谱' } }">色谱质谱</RouterLink></li>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '材料表征' } }">材料表征</RouterLink></li>
        </ul>
      </div>

      <div class="footer-col">
        <h4>演示说明</h4>
        <ul class="footer-meta">
          <li>所属项目：ResearchEquipmentSharing</li>
          <li>开放时间：按各仪器整点时段预约</li>
          <li>数据说明：本站点为课程演示用途</li>
        </ul>
      </div>
    </div>

    <div class="footer-bottom">
      <div class="container footer-bottom-inner">
        <span>科研设备共享平台 · 课程设计与演示系统</span>
        <span>非官方门户 · 虚构示例仪器与场地数据</span>
      </div>
    </div>
  </footer>
</template>

<script setup>
import AppLogo from './AppLogo.vue'
</script>

<style scoped>
.site-footer {
  background: var(--brand-navy);
  color: #cbd5e1;
  margin-top: 24px;
}

.footer-grid {
  display: grid;
  grid-template-columns: 1.7fr 1fr 1fr 1.3fr;
  gap: 32px;
  padding-top: 44px;
  padding-bottom: 36px;
}

.footer-brand-row {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.footer-brand-title {
  font-size: 16px;
  font-weight: 700;
  color: #ffffff;
}

.footer-desc {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: #a8bbd1;
  max-width: 320px;
}

.footer-col h4 {
  margin: 0 0 12px;
  font-size: 14px;
  font-weight: 600;
  color: #ffffff;
}

.footer-col ul {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
}

.footer-col a {
  color: #a8bbd1;
  transition: color 0.15s ease;
}

.footer-col a:hover {
  color: #ffffff;
}

.footer-meta li {
  color: #a8bbd1;
}

.footer-bottom {
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}

.footer-bottom-inner {
  padding-top: 16px;
  padding-bottom: 16px;
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 12px;
  color: #8aa3bf;
  flex-wrap: wrap;
}

@media (max-width: 860px) {
  .footer-grid {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 560px) {
  .footer-grid {
    grid-template-columns: 1fr;
    gap: 24px;
  }
}
</style>

<template>
  <footer class="portal-footer">
    <div class="container footer-grid">
      <div class="footer-brand">
        <div class="footer-brand-row">
          <PortalLogo :size="32" />
          <div>
            <div class="footer-title">河北工业大学 · 大型科研仪器共享平台</div>
            <div class="footer-sub">课程设计与演示系统 · 非学校官方门户</div>
          </div>
        </div>
        <p class="footer-desc">
          聚焦跨校区科研设备开放共享、透明机时查询、在线预约审批与服务质量评价，全部功能基于本项目自研前后端与示例数据运行。
        </p>
      </div>

      <div class="footer-col">
        <h4>平台栏目</h4>
        <ul>
          <li><RouterLink to="/">首页</RouterLink></li>
          <li><RouterLink to="/instruments">预约服务</RouterLink></li>
          <li><RouterLink to="/overview">平台概况</RouterLink></li>
          <li><RouterLink to="/downloads">文档下载</RouterLink></li>
          <li><RouterLink to="/news">通知公告</RouterLink></li>
          <li><RouterLink to="/guide">帮助指南</RouterLink></li>
        </ul>
      </div>

      <div class="footer-col">
        <h4>仪器分类</h4>
        <ul>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '显微成像' } }">显微成像</RouterLink></li>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '光谱分析' } }">光谱分析</RouterLink></li>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '色谱质谱' } }">色谱质谱</RouterLink></li>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '材料表征' } }">材料表征</RouterLink></li>
          <li><RouterLink :to="{ path: '/instruments', query: { category: '生命科学' } }">生命科学</RouterLink></li>
        </ul>
      </div>

      <div class="footer-col">
        <h4>服务说明</h4>
        <ul class="footer-meta">
          <li>所属项目：ResearchEquipmentSharing</li>
          <li>覆盖校区：北辰校区 / 红桥校区</li>
          <li>预约窗口：未来 30 天内整点时段</li>
          <li>免责提示：示例数据仅作课程演示</li>
        </ul>
      </div>
    </div>

    <div class="footer-bottom">
      <div class="container footer-bottom-inner">
        <span>大型科研仪器共享平台 · 河北工业大学课程设计演示</span>
        <span>Vue 3 + Spring Boot + MySQL 8 · 非官方系统</span>
      </div>
    </div>
  </footer>
</template>

<script setup>
import PortalLogo from './PortalLogo.vue'
</script>

<style scoped>
.portal-footer {
  background: #144a8e;
  color: #dce9f8;
  margin-top: 32px;
}

.footer-grid {
  display: grid;
  grid-template-columns: 1.7fr 0.9fr 0.9fr 1.2fr;
  gap: 32px;
  padding-top: 38px;
  padding-bottom: 30px;
}

.footer-brand-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.footer-title {
  font-size: 15px;
  font-weight: 700;
  color: #ffffff;
}

.footer-sub {
  font-size: 12px;
  color: #b7d3f2;
}

.footer-desc {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: #c6dcf4;
  max-width: 340px;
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
  gap: 7px;
  font-size: 13px;
}

.footer-col a {
  color: #c6dcf4;
  transition: color 0.15s ease;
}

.footer-col a:hover {
  color: #ffffff;
  text-decoration: underline;
}

.footer-meta li {
  color: #c6dcf4;
}

.footer-bottom {
  background: #0f3d76;
}

.footer-bottom-inner {
  padding-top: 14px;
  padding-bottom: 14px;
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 12px;
  color: #aec9ea;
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
    gap: 22px;
  }
}
</style>

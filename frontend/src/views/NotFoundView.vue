<template>
  <div class="container not-found-wrap">
    <div class="card card-pad not-found-card">
      <div class="code tabular">404</div>
      <h1>页面不存在</h1>
      <p>您访问的地址可能已变更或暂未开放，请返回首页或仪器预约大厅继续浏览。</p>
      <div class="actions">
        <RouterLink to="/" class="btn btn-primary">返回首页</RouterLink>
        <RouterLink to="/instruments" class="btn btn-secondary">仪器预约大厅</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.not-found-wrap {
  padding: 80px 24px;
  display: flex;
  justify-content: center;
}

.not-found-card {
  max-width: 460px;
  width: 100%;
  text-align: center;
  padding: 40px 28px;
}

.code {
  font-size: 48px;
  font-weight: 800;
  color: var(--brand-blue);
  line-height: 1;
}

h1 {
  margin: 12px 0 8px;
  font-size: 22px;
  color: var(--text-main);
}

p {
  margin: 0 0 24px;
  color: var(--text-muted);
  font-size: 14px;
}

.actions {
  display: flex;
  justify-content: center;
  gap: 10px;
  flex-wrap: wrap;
}
</style>

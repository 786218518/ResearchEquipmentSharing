<template>
  <div>
    <section class="page-header">
      <div class="container page-header-inner">
        <div>
          <h1 class="page-title">使用指南</h1>
          <p class="page-subtitle">预约规则、角色权限与跨校区上机注意事项</p>
        </div>
        <RouterLink to="/instruments" class="btn btn-primary">前往预约仪器</RouterLink>
      </div>
    </section>

    <section class="container guide-section">
      <div class="steps-grid">
        <div v-for="item in USAGE_GUIDE_STEPS" :key="item.step" class="card card-pad step-card">
          <div class="step-num tabular">STEP {{ item.step }}</div>
          <h2 class="step-title">{{ item.title }}</h2>
          <p class="step-desc">{{ item.desc }}</p>
        </div>
      </div>

      <div class="guide-grid">
        <section class="card card-pad">
          <h2 class="block-title">
            <ShieldCheck :size="19" class="title-icon" />
            <span>预约规则说明</span>
          </h2>
          <ul class="rule-list">
            <li><strong>可约时间范围：</strong>仅支持预约未来 30 天内（含北京时间当天）且尚未过去的整点 1 小时时段。</li>
            <li><strong>时段占用逻辑：</strong>提交后的“待审批”及“已通过”预约均会占用该机时；若被驳回或用户主动取消，时段自动释放。</li>
            <li><strong>审核与状态：</strong>仅主管部门审核通过且状态为“可预约”的仪器对外开放；处于“维护中”的仪器暂停新增预约。</li>
            <li><strong>取消与评价：</strong>普通用户仅可取消本人“待审批”订单；管理单位确认“已完成”后，可提交一次 1–5 星评分与评价。</li>
          </ul>
        </section>

        <section class="card card-pad">
          <h2 class="block-title">
            <Users :size="19" class="title-icon" />
            <span>平台角色分工</span>
          </h2>
          <div class="role-cards">
            <div class="role-item">
              <div class="role-name">普通用户（USER）</div>
              <p>浏览仪器、查询机时、提交预约、查看审批结果与驳回原因、取消待审订单、完成后评分及提交意见建议。</p>
            </div>
            <div class="role-item">
              <div class="role-name">管理单位（UNIT）</div>
              <p>填报与修改本单位仪器（修改后需重新审核）、切换维护状态、审批本单位预约订单并确认已完成上机。</p>
            </div>
            <div class="role-item">
              <div class="role-name">主管部门（ADMIN）</div>
              <p>审核全平台入驻仪器、启停用户及单位账号、查看平台运行统计、发布通知公告并回复意见建议。</p>
            </div>
          </div>
        </section>
      </div>

      <section class="card card-pad faq-card">
        <h2 class="block-title">常见问题</h2>
        <div class="faq-list">
          <div v-for="faq in faqs" :key="faq.q" class="faq-item">
            <h3 class="faq-q">{{ faq.q }}</h3>
            <p class="faq-a">{{ faq.a }}</p>
          </div>
        </div>
      </section>
    </section>
  </div>
</template>

<script setup>
import { ShieldCheck, Users } from 'lucide-vue-next'
import { USAGE_GUIDE_STEPS } from '@/constants/domain'

const faqs = [
  {
    q: '为什么某个整点时段显示为灰色不可预约？',
    a: '该时段可能已过期、已有待审批/已通过预约占用，或者该仪器当前处于维护状态。您可以切换日期或查看同类别其他仪器。'
  },
  {
    q: '预约提交后多久能收到审批结果？',
    a: '预约申请会实时进入所属管理单位工作台的待审批列表。您可以随时在个人工作台查看审批状态及驳回原因。'
  },
  {
    q: '修改已通过审核的仪器信息会有什么影响？',
    a: '为保障公开信息准确，管理单位通过编辑接口修改仪器资料后，仪器审核状态会自动变更为待审核，需主管部门再次复核。'
  },
  {
    q: '演示站点中的仪器和校区位置是真实收费设备吗？',
    a: '不是。本项目为课程设计与功能演示系统，所有仪器参数、楼室位置与公告内容均为虚构示例数据。'
  }
]
</script>

<style scoped>
.guide-section {
  padding-top: 28px;
  padding-bottom: 52px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.steps-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.step-card {
  border-top: 3px solid var(--brand-blue);
}

.step-num {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: var(--brand-primary);
}

.step-title {
  margin: 8px 0 6px;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
}

.step-desc {
  margin: 0;
  font-size: 13px;
  color: var(--text-muted);
  line-height: 1.65;
}

.guide-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.block-title {
  margin: 0 0 14px;
  font-size: 18px;
  font-weight: 700;
  color: var(--text-main);
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.title-icon {
  color: var(--brand-primary);
}

.rule-list {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  font-size: 14px;
  line-height: 1.65;
  color: var(--text-body);
}

.role-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.role-item {
  padding: 12px 14px;
  background: var(--surface-subtle);
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
}

.role-name {
  font-weight: 700;
  color: var(--brand-navy);
  font-size: 14px;
}

.role-item p {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}

.faq-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px 28px;
}

.faq-q {
  margin: 0 0 5px;
  font-size: 15px;
  font-weight: 600;
  color: var(--text-main);
}

.faq-a {
  margin: 0;
  font-size: 14px;
  color: var(--text-muted);
  line-height: 1.65;
}

@media (max-width: 960px) {
  .steps-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .guide-grid,
  .faq-list {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .steps-grid {
    grid-template-columns: 1fr;
  }
}
</style>

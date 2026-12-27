<template>
  <div>
    <section class="page-header">
      <div class="container page-header-inner">
        <div>
          <h1 class="page-title">文档下载</h1>
          <p class="page-subtitle">提供基于本系统实际业务规则生成的演示使用说明与填报参考模板（非学校官方文件）</p>
        </div>
      </div>
    </section>

    <section class="container downloads-body">
      <div class="card card-pad">
        <div class="download-list">
          <div v-for="doc in docs" :key="doc.id" class="download-item">
            <div class="doc-icon">
              <FileText :size="20" />
            </div>
            <div class="doc-info">
              <h2 class="doc-title">{{ doc.title }}</h2>
              <p class="doc-desc">{{ doc.desc }}</p>
              <div class="doc-meta">
                <span>格式：{{ doc.format }}</span>
                <span>适用对象：{{ doc.audience }}</span>
              </div>
            </div>
            <button type="button" class="btn btn-primary btn-sm" @click="downloadDoc(doc)">
              <Download :size="15" />
              <span>下载文件</span>
            </button>
          </div>
        </div>
      </div>

      <div class="alert alert-info">
        <Info :size="17" />
        <span>说明：以上文件均由前端根据本项目实际规则实时生成供课程演示使用，不涉及或冒用学校正式规章制度文件。</span>
      </div>
    </section>
  </div>
</template>

<script setup>
import { FileText, Download, Info } from 'lucide-vue-next'
import { USAGE_GUIDE_STEPS, CATEGORIES, CAMPUSES } from '@/constants/domain'

const docs = [
  {
    id: 'user-manual',
    title: '科研设备共享平台使用手册（课程演示版）',
    desc: '包含四步预约流程、时间窗口规则、取消与评价机制及三角色权限说明。',
    format: 'Markdown (.md)',
    audience: '全体用户',
    filename: '科研设备共享平台使用手册.md',
    mime: 'text/markdown;charset=utf-8',
    content: () => [
      '# 科研设备共享平台使用手册（课程演示版）',
      '',
      '> 说明：本手册对应 ResearchEquipmentSharing 课程演示系统，非学校官方制度文件。',
      '',
      '## 一、预约使用流程',
      ...USAGE_GUIDE_STEPS.map((s) => `${s.step}. **${s.title}**：${s.desc}`),
      '',
      '## 二、预约核心规则',
      '- 可预约窗口：北京时间今天起未来 30 天内（含当日）且未开始的整点 1 小时时段。',
      '- 时段占用：待审批（PENDING）与已通过（APPROVED）均占用机时；驳回或取消后自动释放。',
      '- 取消与评价：普通用户可取消本人待审批预约；管理单位确认完成后可提交 1-5 星评价。',
      '',
      '## 三、覆盖分类与校区',
      `- 分类：${CATEGORIES.map((c) => `${c.label}（${c.key}）`).join('、')}`,
      `- 校区：${CAMPUSES.join('、')}`
    ].join('\n')
  },
  {
    id: 'booking-rules',
    title: '预约规则与角色操作速查表',
    desc: '汇总普通用户（USER）、管理单位（UNIT）与主管部门（ADMIN）的核心操作入口与限制。',
    format: '纯文本 (.txt)',
    audience: '演示答辩与测试人员',
    filename: '预约规则与角色操作速查表.txt',
    mime: 'text/plain;charset=utf-8',
    content: () => [
      '科研设备共享平台 - 预约规则与角色操作速查表',
      '========================================',
      '1. 普通用户（USER）：检索筛选、选择时段预约、查看驳回原因、取消待审、完成后评价、提交意见建议。',
      '2. 管理单位（UNIT）：填报/编辑本单位仪器（保存后重新待审）、切换可预约/维护中、审批预约（驳回必填理由）、确认完成。',
      '3. 主管部门（ADMIN）：审核待审仪器、启停普通/单位账号、查看平台统计、发布通知公告、回复意见建议。',
      '',
      '注：正式部署与数据库接入信息请参阅项目 docs/handoff.md。'
    ].join('\n')
  },
  {
    id: 'instrument-template',
    title: '设备信息填报参考模板',
    desc: '包含平台仪器接口所需的全部必填字段与示例取值格式，便于单位整理设备台账。',
    format: 'CSV (.csv)',
    audience: '管理单位（UNIT）',
    filename: '设备信息填报参考模板.csv',
    mime: 'text/csv;charset=utf-8',
    content: () =>
      '\uFEFF' +
      [
        'name,model,category,imageKey,campus,lab,location,status,openStart,openEnd,description,specs',
        '示例扫描电子显微镜,SEM-Demo-100,显微成像,microscope,北辰校区,表征实验室,实验楼 A301,AVAILABLE,09:00,17:00,示例设备简介,分辨率：1.0 nm'
      ].join('\n')
  }
]

function downloadDoc(doc) {
  const blob = new Blob([doc.content()], { type: doc.mime })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = doc.filename
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(url)
}
</script>

<style scoped>
.downloads-body {
  padding-top: 24px;
  padding-bottom: 48px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.download-list {
  display: flex;
  flex-direction: column;
}

.download-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 4px;
  border-bottom: 1px solid var(--border);
}

.download-item:first-child {
  padding-top: 4px;
}

.download-item:last-child {
  border-bottom: none;
  padding-bottom: 4px;
}

.doc-icon {
  width: 44px;
  height: 44px;
  border-radius: 4px;
  background: var(--brand-sky);
  color: var(--brand-blue);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.doc-info {
  flex: 1;
  min-width: 0;
}

.doc-title {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--text-main);
}

.doc-desc {
  margin: 4px 0 6px;
  font-size: 13px;
  color: var(--text-body);
}

.doc-meta {
  display: flex;
  gap: 16px;
  font-size: 12px;
  color: var(--text-muted);
  flex-wrap: wrap;
}

@media (max-width: 640px) {
  .download-item {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>

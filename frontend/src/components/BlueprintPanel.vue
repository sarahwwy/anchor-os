<template>
  <section class="surface-card panel" aria-label="AnchorOS 平台演进蓝图">
    <div class="panel-header">
      <div>
        <h2 class="panel-title">AnchorOS 全景蓝图与演进边界</h2>
        <p class="panel-subtitle">
          设计原则：架构预留“全方位”的扩展空间，执行上严守“先用稳 V1，再按需生长”
        </p>
      </div>
    </div>

    <div class="blueprint-grid">
      <article class="surface-card domain-card">
        <span class="domain-tag live">V1 已上线 · 思维域 Mind</span>
        <h3>思维倾倒箱 & 想法停车场</h3>
        <p>承接脑中所有零散、模糊、随时冒出的想法与情绪，降低大脑后台内存占用。</p>
        <ul class="domain-list">
          <li>1 秒速记 + 四维标签（想法 / 工作 / 生活 / 情绪）</li>
          <li>暂存 / 提拔为主线任务 / 放下 状态闭环</li>
          <li>V2 扩展口：知识卡片沉淀、双链笔记、AI 归类</li>
        </ul>
      </article>

      <article class="surface-card domain-card">
        <span class="domain-tag live">V1 已上线 · 主线域 Work</span>
        <h3>唯一核心主线 & 今日聚焦</h3>
        <p>把当前阶段最重要的一件事钉在最显眼的位置，对抗“同时追 5 条路”的内耗。</p>
        <ul class="domain-list">
          <li>顶部唯一主线锚点 + 持续天数记录</li>
          <li>今日 1~3 件可执行小动作 + 超额温和提醒</li>
          <li>V2 扩展口：求职投递看板、面试复盘库、项目里程碑</li>
        </ul>
      </article>

      <article class="surface-card domain-card">
        <span class="domain-tag live">V1 已上线 · 复盘域 Review</span>
        <h3>每日极简复盘 & 跑偏觉察</h3>
        <p>用最低的心智成本记录推进与岔路，把虚无感转化为真实可见的前进轨迹。</p>
        <ul class="domain-list">
          <li>每日精力/心态 1~5 档状态打点</li>
          <li>「今日推进」与「岔路觉察」双栏沉淀</li>
          <li>V2 扩展口：周度复盘视图、精力与产出趋势图</li>
        </ul>
      </article>

      <article class="surface-card domain-card">
        <span class="domain-tag next">V2 预留 · 生活域 Life</span>
        <h3>作息、习惯与生活事务</h3>
        <p>保持生活基本盘稳定，为主线行动提供持续的精力支撑。</p>
        <ul class="domain-list">
          <li>后端已采用按领域分包（mainline / inbox / review），可直接新增 life 模块</li>
          <li>V1 已使用 H2 文件持久化（./data/anchoros），后续切换 MySQL 仅需 3 行配置</li>
          <li>计划扩展：轻量习惯打卡、睡眠与运动记录、月度收支概览</li>
        </ul>
      </article>
    </div>
  </section>
</template>

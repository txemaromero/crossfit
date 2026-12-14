<script setup>
defineProps({
  subtitle: { type: String, default: 'Sistema de seguimiento de entrenamientos CrossFit' },
})
</script>

<template>
  <main class="auth-layout">
    <section class="card auth-layout__card">
      <header class="auth-layout__header">
        <h1 class="auth-layout__brand">crossfit</h1>
        <p class="muted">{{ subtitle }}</p>
      </header>
      <slot />
    </section>
  </main>
</template>

<style scoped>
.auth-layout {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-6) var(--space-4);
}

.auth-layout__card {
  width: 100%;
  max-width: 420px;
  padding: var(--space-8) var(--space-6);
}

.auth-layout__header {
  text-align: center;
  margin-bottom: var(--space-6);
}

.auth-layout__brand {
  font-size: var(--text-3xl);
  letter-spacing: -0.02em;
  margin-bottom: var(--space-1);
}
</style>

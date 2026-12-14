<script setup>
import AuthLayout from '@/layouts/AuthLayout.vue'
</script>

<template>
  <AuthLayout subtitle="Página no encontrada">
    <div class="stack not-found">
      <p>La página que buscas no existe o se ha movido.</p>
      <RouterLink :to="{ name: 'today' }" class="btn btn-primary btn-block">
        Ir al WOD del día
      </RouterLink>
    </div>
  </AuthLayout>
</template>

<style scoped>
.not-found {
  text-align: center;
}
</style>

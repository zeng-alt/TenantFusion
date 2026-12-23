<template>
  <TemplateVersionList kind="form-config" :api="api" />
</template>

<script setup>
import TemplateVersionList from '../components/TemplateVersionList.vue'
import api from './api'

defineOptions({ name: 'FormConfigDetail' })
</script>

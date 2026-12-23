<template>
  <TemplateVersionList kind="process" :api="api" />
</template>

<script setup>
import TemplateVersionList from '../components/TemplateVersionList.vue'
import api from './api'

defineOptions({ name: 'ProcessTemplateDetail' })
</script>

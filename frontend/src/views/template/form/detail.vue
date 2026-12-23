<template>
  <TemplateVersionList kind="form" :api="api" />
</template>

<script setup>
import TemplateVersionList from '../components/TemplateVersionList.vue'
import api from './api'

defineOptions({ name: 'FormTemplateDetail' })
</script>

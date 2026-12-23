<template>
  <TemplateCatalog kind="form" :api="api" />
</template>

<script setup>
import TemplateCatalog from '../components/TemplateCatalog.vue'
import api from './api'

defineOptions({ name: 'FormTemplateMgt' })
</script>

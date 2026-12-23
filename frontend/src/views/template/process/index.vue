<template>
  <TemplateCatalog kind="process" :api="api" />
</template>

<script setup>
import TemplateCatalog from '../components/TemplateCatalog.vue'
import api from './api'

defineOptions({ name: 'ProcessTemplateMgt' })
</script>

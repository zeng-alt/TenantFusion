<template>
  <TemplateCatalog kind="form-config" :api="api" />
</template>

<script setup>
import TemplateCatalog from '../components/TemplateCatalog.vue'
import api from './api'

defineOptions({ name: 'FormConfigMgt' })
</script>

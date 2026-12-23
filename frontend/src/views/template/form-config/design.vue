<template>
  <FormConfigDesigner :template="template" @close="close" @saved="close" />
</template>

<script setup>
import { useDesignerPage } from '../useDesignerPage'
import FormConfigDesigner from './components/FormConfigDesigner.vue'

defineOptions({ name: 'FormConfigDesignPage' })

const { template, close } = useDesignerPage('form-config')
</script>

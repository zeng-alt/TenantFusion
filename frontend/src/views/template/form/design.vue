<template>
  <FormDesigner :template="template" @close="close" @saved="close" />
</template>

<script setup>
import { useDesignerPage } from '../useDesignerPage'
import FormDesigner from './components/FormDesigner.vue'

defineOptions({ name: 'FormDesignPage' })

const { template, close } = useDesignerPage('form')
</script>

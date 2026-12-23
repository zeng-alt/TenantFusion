<template>
  <ProcessDesigner :template="template" @close="close" @saved="close" />
</template>

<script setup>
import { useDesignerPage } from '../useDesignerPage'
import ProcessDesigner from './components/ProcessDesigner.vue'

defineOptions({ name: 'ProcessDesignPage' })

const { template, close } = useDesignerPage('process')
</script>

// content is null until the OCR worker has reported back, an empty string means no text was found
export function ocrStatus(doc) {
  if (!doc.fileName) return null
  if (doc.content === null) return 'processing'
  return doc.content ? 'done' : 'empty'
}

export const isProcessing = (doc) => ocrStatus(doc) === 'processing'

// how often pages reload documents that are still being processed
export const POLL_INTERVAL = 3000

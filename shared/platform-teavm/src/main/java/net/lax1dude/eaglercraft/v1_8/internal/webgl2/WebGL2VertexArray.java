/*
 * Copyright (c) 2026 lax1dude / Eagler 26.2. All Rights Reserved.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES.
 */

package net.lax1dude.eaglercraft.v1_8.internal.webgl2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

import org.teavm.jso.webgl.WebGLVertexArrayObject;

/**
 * Ported from com.mojang.blaze3d.opengl.VertexArrayCache — the LEGACY combined-
 * attributes path ONLY (recon §3): the ARB_vertex_attrib_binding "Separate" path
 * is ES3.1+, so WebGL2 must use glVertexAttribPointer + glVertexAttribDivisor
 * exactly like VertexArrayCache.Emulated. WebGL2 provides VAOs natively
 * (createVertexArray/bindVertexArray).
 *
 * baseVertex FOLDING (recon §3, work item 4): GL3.3 threads baseVertex through
 * glDrawElementsBaseVertex; WebGL2 has no baseVertex. FIX: fold it into the
 * vertex-attribute byte offsets — totalOffset += baseVertex * vertexStride — and
 * re-issue the attribute pointers before the draw. COST: when a draw carries a
 * non-zero baseVertex (or a different one than last time), the cached VAO's
 * attribute pointers are re-specified rather than reused; zero-baseVertex draws
 * keep the fast cached path.
 */
public class WebGL2VertexArray {

	private final WebGL2RenderingContextExt gl;
	private final Map<List<VertexFormat>, Entry> formatCache = new HashMap<>();
	private final Map<VertexFormat[], Entry> identityCache = new IdentityHashMap<>();

	public WebGL2VertexArray(final WebGL2RenderingContextExt gl) {
		this.gl = gl;
	}

	// Chromium FPS: one VAO per (vertex format, buffer, start byte). Terrain sections and
	// reused transient buffers then just bind their VAO instead of re-sending every
	// attribute pointer for every draw. Capped; past the cap the shared path is used.
	private static int liveBufferVaos;
	private static final int MAX_BUFFER_VAOS = 12288;
	private static final int MAX_VAOS_PER_BUFFER = 512;
	private int nextFormatIndex;

	static void releaseBufferVaos(final WebGL2RenderingContextExt gl, final java.util.HashMap<Long, Entry> vaos) {
		for (Entry e : vaos.values()) {
			gl.deleteVertexArray(e.id);
			e.deleted = true;
			liveBufferVaos--;
		}
		vaos.clear();
	}

	public static final class Entry {
		final WebGLVertexArrayObject id;
		boolean deleted;
		int formatIndex = -1;
		int singleSlot = -2;
		long lastBaseVertex = -1L;
		VertexFormat[] lastVertexBindings;
		final int[] attributeDivisors = new int[VertexFormat.MAX_VERTEX_ELEMENTS];

		Entry(final WebGLVertexArrayObject id) {
			this.id = id;
			Arrays.fill(this.attributeDivisors, Integer.MIN_VALUE);
		}
	}

	/**
	 * @param baseVertex folded into attribute offsets (in vertices).
	 * @param lastBound  the VAO bound by the previous draw, or null to force a full
	 *                   attribute re-specify (e.g. the vertex buffers changed).
	 */
	public Entry bindVertexArray(final VertexFormat[] vertexBindings, final GpuBufferSlice[] vertexBuffers, final int baseVertex,
			final Entry lastBound) {
		// RenderPipeline owns one stable vertex-format array for its lifetime. Keep an
		// identity fast path so every draw does not allocate an ArrayList and compare
		// sixteen slots through AbstractList.equals(). The measured multiplayer trace
		// spent 6.6 seconds of sampled self time in those two operations alone.
		Entry entry = this.identityCache.get(vertexBindings);
		if (entry == null) {
			// Preserve the original format-sharing behavior for the first encounter of a
			// pipeline array. The copied key is retained only once, never on the hot path.
			List<VertexFormat> listBindings = new ArrayList<>(Arrays.asList(vertexBindings));
			entry = this.formatCache.get(listBindings);
			if (entry == null) {
				WebGLVertexArrayObject id = this.gl.createVertexArray();
				this.gl.bindVertexArray(id);
				entry = new Entry(id);
				this.setupCombinedAttributes(entry, vertexBindings, true, vertexBuffers, baseVertex);
				entry.lastBaseVertex = baseVertex;
				entry.lastVertexBindings = vertexBindings;
				this.formatCache.put(listBindings, entry);
				this.identityCache.put(vertexBindings, entry);
				return entry;
			}
			this.identityCache.put(vertexBindings, entry);
		}

		// Chromium FPS: per-buffer VAO fast path (single vertex-buffer formats only).
		if (entry.singleSlot == -2) {
			int slot = -1;
			for (int i = 0; i < vertexBindings.length; i++) {
				if (vertexBindings[i] != null) {
					slot = slot == -1 ? i : -3;
				}
			}
			entry.singleSlot = slot >= 0 ? slot : -1;
			entry.formatIndex = this.nextFormatIndex++;
		}
		if (entry.singleSlot >= 0 && entry.formatIndex < 4096) {
			final GpuBufferSlice slice = vertexBuffers[entry.singleSlot];
			if (slice != null && slice.buffer() instanceof WebGL2Buffer buf && !buf.isClosed()) {
				final long byteBase = slice.offset() + (long) baseVertex * vertexBindings[entry.singleSlot].getVertexSize();
				final long key = ((long) entry.formatIndex << 44) ^ byteBase;
				Entry child = buf.vaos != null ? buf.vaos.get(key) : null;
				if (child == null && liveBufferVaos < MAX_BUFFER_VAOS && (buf.vaos == null || buf.vaos.size() < MAX_VAOS_PER_BUFFER)) {
					WebGLVertexArrayObject id = this.gl.createVertexArray();
					if (id != null) {
						this.gl.bindVertexArray(id);
						child = new Entry(id);
						child.formatIndex = entry.formatIndex;
						child.singleSlot = entry.singleSlot;
						this.setupCombinedAttributes(child, vertexBindings, true, vertexBuffers, baseVertex);
						child.lastBaseVertex = baseVertex;
						child.lastVertexBindings = vertexBindings;
						if (buf.vaos == null) {
							buf.vaos = new java.util.HashMap<>();
						}
						buf.vaos.put(key, child);
						liveBufferVaos++;
						return child;
					}
				}
				if (child != null) {
					if (child != lastBound) {
						this.gl.bindVertexArray(child.id);
					}
					if (child.lastVertexBindings != vertexBindings) {
						// an equal format from another pipeline: refresh pointers + divisors
						this.setupCombinedAttributes(child, vertexBindings, false, vertexBuffers, baseVertex);
						child.lastVertexBindings = vertexBindings;
					}
					return child;
				}
			}
		}

		// The encoder passes the VAO it knows is currently bound. Terrain batches
		// change baseVertex for almost every draw, but they keep using this same VAO;
		// folding the new offset still requires the pointer updates below, while an
		// identical bindVertexArray call does not.
		if (entry != lastBound) {
			this.gl.bindVertexArray(entry.id);
		}
		// Re-specify attribute pointers if the buffers changed (lastBound == null),
		// the VAO differs from the last bound one, or baseVertex changed (folding).
		if (entry != lastBound || entry.lastBaseVertex != baseVertex || entry.lastVertexBindings != vertexBindings) {
			this.setupCombinedAttributes(entry, vertexBindings, false, vertexBuffers, baseVertex);
			entry.lastBaseVertex = baseVertex;
			entry.lastVertexBindings = vertexBindings;
		}
		return entry;
	}

	private void setupCombinedAttributes(final Entry entry, final VertexFormat[] vertexBindings, final boolean enable,
			final GpuBufferSlice[] vertexBuffers, final int baseVertex) {
		int attributeIndex = 0;
		for (int i = 0; i < vertexBindings.length; i++) {
			VertexFormat vertexBinding = vertexBindings[i];
			if (vertexBinding != null) {
				WebGL2Buffer buffer = (WebGL2Buffer) vertexBuffers[i].buffer();
				this.gl.bindBuffer(WebGL2Const.GL_ARRAY_BUFFER, buffer.handle());
				int vertexSize = vertexBinding.getVertexSize();
				for (VertexFormatElement element : vertexBinding.getElements()) {
					// baseVertex folded here: shift the attribute's start by whole vertices
					long totalOffset = vertexBuffers[i].offset() + element.offset() + (long) baseVertex * vertexSize;
					int glExternalId = WebGL2Const.toGlExternalId(element.format());
					int glType = WebGL2Const.toGlType(element.format());
					boolean isIntegerFormat = WebGL2Const.isGlFormatInteger(glExternalId);
					boolean isNormalizedFormat = WebGL2Const.isFormatNormalized(element.format());
					int channelCount = WebGL2Const.glFormatChannelCount(glExternalId);
					if (enable) {
						this.gl.enableVertexAttribArray(attributeIndex);
					}
					if (isIntegerFormat) {
						this.gl.vertexAttribIPointer(attributeIndex, channelCount, glType, vertexSize, (int) totalOffset);
					} else {
						this.gl.vertexAttribPointer(attributeIndex, channelCount, glType, isNormalizedFormat, vertexSize, (int) totalOffset);
					}
					// Divisors are VAO state and baseVertex does not affect them. The format
					// cache can share equal VertexFormats whose equals() omits stepRate, so
					// retain the last requested value per attribute instead of assuming it.
					int stepRate = vertexBinding.getStepRate();
					if (entry.attributeDivisors[attributeIndex] != stepRate) {
						this.gl.vertexAttribDivisor(attributeIndex, stepRate);
						entry.attributeDivisors[attributeIndex] = stepRate;
					}
					attributeIndex++;
				}
			}
		}
	}
}

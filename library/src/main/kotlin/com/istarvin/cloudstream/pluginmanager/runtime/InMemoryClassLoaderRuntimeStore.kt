package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.ClassLoaderStore
import java.net.URLClassLoader

class InMemoryClassLoaderStore : InMemoryPathBoundStore<URLClassLoader>(), ClassLoaderStore
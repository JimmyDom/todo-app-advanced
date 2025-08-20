package com.example.todoapp.background;

import dagger.hilt.InstallIn;
import dagger.hilt.codegen.OriginatingElement;
import dagger.hilt.components.SingletonComponent;
import dagger.hilt.internal.GeneratedEntryPoint;
import javax.annotation.processing.Generated;

@OriginatingElement(
    topLevelClass = SyncWorkerTest.class
)
@GeneratedEntryPoint
@InstallIn(SingletonComponent.class)
@Generated("dagger.hilt.processor.internal.root.TestInjectorGenerator")
public interface SyncWorkerTest_GeneratedInjector {
  void injectTest(SyncWorkerTest syncWorkerTest);
}
